package com.ticketrush.reservations.application;

import com.ticketrush.common.exception.ForbiddenOperationException;
import com.ticketrush.common.exception.InvalidEventStateException;
import com.ticketrush.common.exception.InvalidReservationStateException;
import com.ticketrush.common.exception.PurchaseLimitExceededException;
import com.ticketrush.common.exception.ResourceNotFoundException;
import com.ticketrush.common.exception.SeatConflictException;
import com.ticketrush.events.Event;
import com.ticketrush.events.EventStatus;
import com.ticketrush.events.TicketCategory;
import com.ticketrush.events.application.EventAccessService;
import com.ticketrush.infrastructure.outbox.OutboxWriter;
import com.ticketrush.reservations.Reservation;
import com.ticketrush.reservations.ReservationItem;
import com.ticketrush.reservations.ReservationItemRepository;
import com.ticketrush.reservations.ReservationRepository;
import com.ticketrush.reservations.ReservationStatus;
import com.ticketrush.reservations.api.dto.ReservationRequest;
import com.ticketrush.reservations.api.dto.ReservationResponse;
import com.ticketrush.reservations.api.dto.ReservedSeatDto;
import com.ticketrush.seats.EventSeat;
import com.ticketrush.seats.EventSeatRepository;
import com.ticketrush.users.UserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
@Transactional
public class ReservationService {

    private final ReservationRepository reservationRepository;
    private final ReservationItemRepository reservationItemRepository;
    private final EventAccessService eventAccessService;
    private final EventSeatRepository eventSeatRepository;
    private final UserRepository userRepository;
    private final OutboxWriter outboxWriter;
    private final Clock clock;
    private final Duration reservationTtl;

    public ReservationService(
            ReservationRepository reservationRepository,
            ReservationItemRepository reservationItemRepository,
            EventAccessService eventAccessService,
            EventSeatRepository eventSeatRepository,
            UserRepository userRepository,
            OutboxWriter outboxWriter,
            Clock clock,
            @Value("${app.reservation.ttl-minutes}") long reservationTtlMinutes
    ) {
        this.reservationRepository = reservationRepository;
        this.reservationItemRepository = reservationItemRepository;
        this.eventAccessService = eventAccessService;
        this.eventSeatRepository = eventSeatRepository;
        this.userRepository = userRepository;
        this.outboxWriter = outboxWriter;
        this.clock = clock;
        this.reservationTtl = Duration.ofMinutes(reservationTtlMinutes);
    }

    public ReservationResponse reserve(UUID userId, ReservationRequest request) {
        Event event = eventAccessService.load(request.eventId());
        Instant now = clock.instant();
        validateSaleWindow(event, now);

        List<UUID> seatIds = request.seatIds().stream().distinct().sorted(Comparator.naturalOrder()).toList();
        if (seatIds.size() != request.seatIds().size()) {
            throw new SeatConflictException("Duplicate seat in request");
        }
        if (seatIds.size() > event.getMaxPerCustomer()) {
            throw new PurchaseLimitExceededException("Requested seats exceed the per-customer limit");
        }
        long alreadyHeld = reservationItemRepository.countLiveSeatsByUserAndEvent(userId, event.getId());
        if (alreadyHeld + seatIds.size() > event.getMaxPerCustomer()) {
            throw new PurchaseLimitExceededException("Per-customer ticket limit exceeded");
        }

        List<EventSeat> seats = eventSeatRepository.findAllById(seatIds);
        if (seats.size() != seatIds.size()) {
            throw new ResourceNotFoundException("One or more seats do not belong to this event");
        }
        Map<UUID, EventSeat> seatById = new LinkedHashMap<>();
        seats.forEach(seat -> seatById.put(seat.getId(), seat));

        Reservation reservation = new Reservation();
        reservation.setUser(userRepository.getReferenceById(userId));
        reservation.setEvent(event);
        reservation.setStatus(ReservationStatus.ACTIVE);
        reservation.setCreatedAt(now);
        reservation.setExpiresAt(now.plus(reservationTtl));
        reservation = reservationRepository.saveAndFlush(reservation);

        List<ReservationItem> items = new ArrayList<>();
        long totalMinor = 0;
        for (UUID seatId : seatIds) {
            EventSeat seat = seatById.get(seatId);
            if (!seat.getEvent().getId().equals(event.getId())) {
                throw new SeatConflictException("Seat does not belong to this event");
            }
            int updated = eventSeatRepository.reserveSeat(seatId, event.getId(), reservation.getId());
            if (updated != 1) {
                throw new SeatConflictException("One or more seats are no longer available");
            }

            TicketCategory category = seat.getCategory();
            ReservationItem item = new ReservationItem();
            item.setReservation(reservation);
            item.setEventSeat(seat);
            item.setCategory(category);
            item.setPriceMinor(category.getPriceMinor());
            items.add(item);
            totalMinor += category.getPriceMinor();
        }
        reservationItemRepository.saveAll(items);

        outboxWriter.append(
                "RESERVATION",
                reservation.getId(),
                "RESERVATION_CREATED",
                Map.of(
                        "reservationId", reservation.getId(),
                        "eventId", event.getId(),
                        "userId", userId,
                        "expiresAt", reservation.getExpiresAt().toString()
                )
        );

        return toResponse(reservation, items, now, totalMinor);
    }

    @Transactional(readOnly = true)
    public ReservationResponse get(UUID userId, UUID reservationId) {
        Reservation reservation = reservationRepository.findById(reservationId)
                .orElseThrow(() -> new ResourceNotFoundException("Reservation not found"));
        assertOwner(reservation, userId);
        List<ReservationItem> items = reservationItemRepository.findByReservationIdOrderById(reservationId);
        return toResponse(reservation, items, clock.instant(), total(items));
    }

    public ReservationResponse cancel(UUID userId, UUID reservationId) {
        Reservation reservation = reservationRepository.findByIdForUpdate(reservationId)
                .orElseThrow(() -> new ResourceNotFoundException("Reservation not found"));
        assertOwner(reservation, userId);
        Instant now = clock.instant();

        if (reservation.getStatus() == ReservationStatus.CANCELLED) {
            return toResponse(
                    reservation,
                    reservationItemRepository.findByReservationIdOrderById(reservationId),
                    now,
                    total(reservationItemRepository.findByReservationIdOrderById(reservationId))
            );
        }
        if (reservation.getStatus() != ReservationStatus.ACTIVE) {
            throw new InvalidReservationStateException("Only active reservations can be cancelled");
        }
        if (!reservation.getExpiresAt().isAfter(now)) {
            expire(reservation, now);
            List<ReservationItem> items = reservationItemRepository.findByReservationIdOrderById(reservationId);
            return toResponse(reservation, items, now, total(items));
        }

        reservation.setStatus(ReservationStatus.CANCELLED);
        reservation.setCancelledAt(now);
        reservationItemRepository.updateStatus(
                reservationId,
                com.ticketrush.reservations.ReservationItemStatus.ACTIVE,
                com.ticketrush.reservations.ReservationItemStatus.CANCELLED
        );
        releaseSeats(reservation);
        outboxWriter.append(
                "RESERVATION",
                reservationId,
                "RESERVATION_CANCELLED",
                Map.of("reservationId", reservationId, "eventId", reservation.getEvent().getId())
        );

        List<ReservationItem> items = reservationItemRepository.findByReservationIdOrderById(reservationId);
        return toResponse(reservation, items, now, total(items));
    }

    public void expireOne(UUID reservationId) {
        Reservation reservation = reservationRepository.findByIdForUpdate(reservationId).orElse(null);
        if (reservation == null) {
            return;
        }
        Instant now = clock.instant();
        if (reservation.getStatus() != ReservationStatus.ACTIVE || reservation.getExpiresAt().isAfter(now)) {
            return;
        }
        expire(reservation, now);
    }

    private void expire(Reservation reservation, Instant now) {
        reservation.setStatus(ReservationStatus.EXPIRED);
        reservationItemRepository.updateStatus(
                reservation.getId(),
                com.ticketrush.reservations.ReservationItemStatus.ACTIVE,
                com.ticketrush.reservations.ReservationItemStatus.EXPIRED
        );
        releaseSeats(reservation);
        outboxWriter.append(
                "RESERVATION",
                reservation.getId(),
                "RESERVATION_EXPIRED",
                Map.of(
                        "reservationId", reservation.getId(),
                        "eventId", reservation.getEvent().getId()
                )
        );
    }

    private void releaseSeats(Reservation reservation) {
        eventSeatRepository.releaseReservedSeats(reservation.getId());
    }

    private void validateSaleWindow(Event event, Instant now) {
        if (event.getStatus() != EventStatus.ON_SALE) {
            throw new InvalidEventStateException("Event is not on sale");
        }
        if (now.isBefore(event.getSaleStartAt()) || !now.isBefore(event.getSaleEndAt())) {
            throw new InvalidEventStateException("Ticket sale window is closed");
        }
    }

    private void assertOwner(Reservation reservation, UUID userId) {
        if (!reservation.getUser().getId().equals(userId)) {
            throw new ForbiddenOperationException("You do not own this reservation");
        }
    }

    private ReservationResponse toResponse(
            Reservation reservation,
            List<ReservationItem> items,
            Instant serverNow,
            long totalMinor
    ) {
        List<ReservedSeatDto> seats = items.stream()
                .map(item -> new ReservedSeatDto(
                        item.getEventSeat().getId(),
                        item.getEventSeat().getLabel(),
                        item.getCategory().getName(),
                        item.getCategory().getCategoryCode(),
                        item.getPriceMinor()
                ))
                .toList();
        return new ReservationResponse(
                reservation.getId(),
                reservation.getEvent().getId(),
                reservation.getStatus(),
                reservation.getExpiresAt(),
                serverNow,
                seats,
                totalMinor
        );
    }

    private long total(List<ReservationItem> items) {
        return items.stream().mapToLong(ReservationItem::getPriceMinor).sum();
    }
}
