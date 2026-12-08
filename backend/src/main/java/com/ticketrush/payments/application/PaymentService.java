package com.ticketrush.payments.application;

import com.ticketrush.common.exception.ForbiddenOperationException;
import com.ticketrush.common.exception.InvalidReservationStateException;
import com.ticketrush.common.exception.PaymentFailedException;
import com.ticketrush.common.exception.ResourceNotFoundException;
import com.ticketrush.infrastructure.outbox.OutboxWriter;
import com.ticketrush.payments.Payment;
import com.ticketrush.payments.PaymentRepository;
import com.ticketrush.payments.PaymentStatus;
import com.ticketrush.payments.api.dto.PaymentResponse;
import com.ticketrush.reservations.Reservation;
import com.ticketrush.reservations.ReservationItem;
import com.ticketrush.reservations.ReservationItemRepository;
import com.ticketrush.reservations.ReservationItemStatus;
import com.ticketrush.reservations.ReservationRepository;
import com.ticketrush.reservations.ReservationStatus;
import com.ticketrush.seats.EventSeatRepository;
import com.ticketrush.tickets.Ticket;
import com.ticketrush.tickets.TicketRepository;
import com.ticketrush.tickets.TicketStatus;
import com.ticketrush.tickets.api.dto.TicketResponse;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

@Service
@Transactional
public class PaymentService {

    private final PaymentRepository paymentRepository;
    private final ReservationRepository reservationRepository;
    private final ReservationItemRepository reservationItemRepository;
    private final EventSeatRepository eventSeatRepository;
    private final TicketRepository ticketRepository;
    private final PaymentProvider paymentProvider;
    private final OutboxWriter outboxWriter;
    private final Clock clock;

    public PaymentService(
            PaymentRepository paymentRepository,
            ReservationRepository reservationRepository,
            ReservationItemRepository reservationItemRepository,
            EventSeatRepository eventSeatRepository,
            TicketRepository ticketRepository,
            PaymentProvider paymentProvider,
            OutboxWriter outboxWriter,
            Clock clock
    ) {
        this.paymentRepository = paymentRepository;
        this.reservationRepository = reservationRepository;
        this.reservationItemRepository = reservationItemRepository;
        this.eventSeatRepository = eventSeatRepository;
        this.ticketRepository = ticketRepository;
        this.paymentProvider = paymentProvider;
        this.outboxWriter = outboxWriter;
        this.clock = clock;
    }

    public PaymentResponse confirm(UUID userId, UUID reservationId, String idempotencyKey) {
        Reservation reservation = reservationRepository.findByIdForUpdate(reservationId)
                .orElseThrow(() -> new ResourceNotFoundException("Reservation not found"));
        assertOwner(reservation, userId);

        if (reservation.getStatus() == ReservationStatus.CONFIRMED) {
            return confirmedResponse(reservationId);
        }
        if (reservation.getStatus() != ReservationStatus.ACTIVE) {
            throw new InvalidReservationStateException("Only active reservations can be paid");
        }

        Instant now = clock.instant();
        if (!reservation.getExpiresAt().isAfter(now)) {
            throw new InvalidReservationStateException("Reservation has expired");
        }

        List<ReservationItem> items = reservationItemRepository.findByReservationIdOrderById(reservationId);
        if (items.isEmpty()) {
            throw new InvalidReservationStateException("Reservation has no seats");
        }
        long amountMinor = items.stream().mapToLong(ReservationItem::getPriceMinor).sum();
        String currency = reservation.getEvent().getCurrency();

        PaymentResult result = paymentProvider.charge(reservationId, amountMinor, currency, idempotencyKey);
        if (!"SUCCEEDED".equalsIgnoreCase(result.status())) {
            throw new PaymentFailedException("Payment provider did not approve the payment");
        }

        Payment payment = new Payment();
        payment.setReservation(reservation);
        payment.setProvider(result.provider());
        payment.setProviderPaymentId(result.providerPaymentId());
        payment.setAmountMinor(amountMinor);
        payment.setCurrency(currency);
        payment.setStatus(PaymentStatus.SUCCEEDED);
        payment.setCreatedAt(now);
        payment = paymentRepository.saveAndFlush(payment);

        reservation.setStatus(ReservationStatus.CONFIRMED);
        reservation.setConfirmedAt(now);
        reservationItemRepository.updateStatus(
                reservationId,
                ReservationItemStatus.ACTIVE,
                ReservationItemStatus.CONFIRMED
        );
        eventSeatRepository.sellReservedSeats(reservationId);

        List<Ticket> tickets = new ArrayList<>();
        for (ReservationItem item : items) {
            Ticket ticket = new Ticket();
            ticket.setReservationItem(item);
            ticket.setEvent(reservation.getEvent());
            ticket.setCode(generateTicketCode());
            ticket.setStatus(TicketStatus.VALID);
            ticket.setIssuedAt(now);
            tickets.add(ticket);
        }
        ticketRepository.saveAll(tickets);

        outboxWriter.append(
                "RESERVATION",
                reservationId,
                "RESERVATION_CONFIRMED",
                Map.of(
                        "reservationId", reservationId,
                        "paymentId", payment.getId(),
                        "amountMinor", amountMinor,
                        "currency", currency
                )
        );
        outboxWriter.append(
                "RESERVATION",
                reservationId,
                "TICKETS_ISSUED",
                Map.of("reservationId", reservationId, "ticketCount", tickets.size())
        );

        return toResponse(payment, tickets);
    }

    private PaymentResponse confirmedResponse(UUID reservationId) {
        Payment payment = paymentRepository.findByReservationId(reservationId)
                .orElseThrow(() -> new ResourceNotFoundException("Payment not found"));
        List<Ticket> tickets = ticketRepository.findByReservationItemReservationIdOrderById(reservationId);
        return toResponse(payment, tickets);
    }

    private void assertOwner(Reservation reservation, UUID userId) {
        if (!reservation.getUser().getId().equals(userId)) {
            throw new ForbiddenOperationException("You do not own this reservation");
        }
    }

    private String generateTicketCode() {
        return "TR-" + UUID.randomUUID().toString().replace("-", "").substring(0, 12).toUpperCase(Locale.ROOT);
    }

    private PaymentResponse toResponse(Payment payment, List<Ticket> tickets) {
        List<TicketResponse> ticketResponses = tickets.stream()
                .map(ticket -> new TicketResponse(
                        ticket.getId(),
                        ticket.getCode(),
                        ticket.getEvent().getId(),
                        ticket.getReservationItem().getEventSeat().getLabel(),
                        ticket.getStatus()
                ))
                .toList();
        return new PaymentResponse(
                payment.getId(),
                payment.getReservation().getId(),
                payment.getProvider(),
                payment.getProviderPaymentId(),
                payment.getAmountMinor(),
                payment.getCurrency(),
                payment.getStatus(),
                ticketResponses
        );
    }
}
