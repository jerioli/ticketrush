package com.ticketrush.reservations.application;

import com.ticketrush.common.exception.PurchaseLimitExceededException;
import com.ticketrush.common.exception.SeatConflictException;
import com.ticketrush.events.Event;
import com.ticketrush.events.EventStatus;
import com.ticketrush.events.TicketCategory;
import com.ticketrush.events.TicketCategoryCode;
import com.ticketrush.events.application.EventAccessService;
import com.ticketrush.infrastructure.outbox.OutboxWriter;
import com.ticketrush.reservations.Reservation;
import com.ticketrush.reservations.ReservationItem;
import com.ticketrush.reservations.ReservationItemRepository;
import com.ticketrush.reservations.ReservationItemStatus;
import com.ticketrush.reservations.ReservationRepository;
import com.ticketrush.reservations.ReservationStatus;
import com.ticketrush.reservations.api.dto.ReservationRequest;
import com.ticketrush.reservations.api.dto.ReservationResponse;
import com.ticketrush.seats.EventSeat;
import com.ticketrush.seats.EventSeatRepository;
import com.ticketrush.users.User;
import com.ticketrush.users.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ReservationServiceTest {

    private static final Instant NOW = Instant.parse("2026-01-01T00:00:00Z");
    private static final UUID USER_ID = UUID.randomUUID();
    private static final UUID EVENT_ID = UUID.randomUUID();
    private static final UUID RESERVATION_ID = UUID.randomUUID();

    @Mock
    private ReservationRepository reservationRepository;

    @Mock
    private ReservationItemRepository reservationItemRepository;

    @Mock
    private EventAccessService eventAccessService;

    @Mock
    private EventSeatRepository eventSeatRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private OutboxWriter outboxWriter;

    private ReservationService reservationService;

    @BeforeEach
    void setUp() {
        reservationService = new ReservationService(
                reservationRepository,
                reservationItemRepository,
                eventAccessService,
                eventSeatRepository,
                userRepository,
                outboxWriter,
                Clock.fixed(NOW, ZoneOffset.UTC),
                5
        );
    }

    @Test
    void reserveCreatesHoldsForAvailableSeats() {
        UUID firstSeatId = UUID.randomUUID();
        UUID secondSeatId = UUID.randomUUID();
        Event event = event(6);
        EventSeat firstSeat = seat(firstSeatId, event, 1500L);
        EventSeat secondSeat = seat(secondSeatId, event, 2500L);
        ReservationRequest request = new ReservationRequest(EVENT_ID, List.of(secondSeatId, firstSeatId));

        when(eventAccessService.load(EVENT_ID)).thenReturn(event);
        when(reservationItemRepository.countLiveSeatsByUserAndEvent(USER_ID, EVENT_ID)).thenReturn(0L);
        when(eventSeatRepository.findAllById(any())).thenReturn(List.of(firstSeat, secondSeat));
        when(reservationRepository.saveAndFlush(any())).thenAnswer(invocation -> {
            Reservation reservation = invocation.getArgument(0);
            reservation.setId(RESERVATION_ID);
            return reservation;
        });
        when(eventSeatRepository.reserveSeat(any(), eq(EVENT_ID), eq(RESERVATION_ID))).thenReturn(1);
        when(reservationItemRepository.saveAll(any())).thenAnswer(invocation -> invocation.getArgument(0));

        ReservationResponse response = reservationService.reserve(USER_ID, request);

        assertEquals(RESERVATION_ID, response.id());
        assertEquals(ReservationStatus.ACTIVE, response.status());
        assertEquals(4000L, response.totalMinor());
        assertEquals(2, response.seats().size());
        verify(eventSeatRepository).reserveSeat(firstSeatId, EVENT_ID, RESERVATION_ID);
        verify(eventSeatRepository).reserveSeat(secondSeatId, EVENT_ID, RESERVATION_ID);
        verify(outboxWriter).append(
                eq("RESERVATION"),
                eq(RESERVATION_ID),
                eq("RESERVATION_CREATED"),
                any()
        );
    }

    @Test
    void reserveRejectsUnavailableSeat() {
        UUID seatId = UUID.randomUUID();
        Event event = event(6);
        EventSeat seat = seat(seatId, event, 1500L);

        when(eventAccessService.load(EVENT_ID)).thenReturn(event);
        when(reservationItemRepository.countLiveSeatsByUserAndEvent(USER_ID, EVENT_ID)).thenReturn(0L);
        when(eventSeatRepository.findAllById(any())).thenReturn(List.of(seat));
        when(reservationRepository.saveAndFlush(any())).thenAnswer(invocation -> {
            Reservation reservation = invocation.getArgument(0);
            reservation.setId(RESERVATION_ID);
            return reservation;
        });
        when(eventSeatRepository.reserveSeat(seatId, EVENT_ID, RESERVATION_ID)).thenReturn(0);

        assertThrows(
                SeatConflictException.class,
                () -> reservationService.reserve(USER_ID, new ReservationRequest(EVENT_ID, List.of(seatId)))
        );
    }

    @Test
    void reserveEnforcesPerCustomerLimit() {
        Event event = event(6);
        when(eventAccessService.load(EVENT_ID)).thenReturn(event);
        when(reservationItemRepository.countLiveSeatsByUserAndEvent(USER_ID, EVENT_ID)).thenReturn(6L);

        assertThrows(
                PurchaseLimitExceededException.class,
                () -> reservationService.reserve(
                        USER_ID,
                        new ReservationRequest(EVENT_ID, List.of(UUID.randomUUID()))
                )
        );
    }

    @Test
    void cancelReleasesReservedSeats() {
        Reservation reservation = reservation(NOW.plusSeconds(300));
        EventSeat seat = seat(UUID.randomUUID(), reservation.getEvent(), 1500L);
        ReservationItem item = item(reservation, seat);

        when(reservationRepository.findByIdForUpdate(RESERVATION_ID)).thenReturn(Optional.of(reservation));
        when(reservationItemRepository.findByReservationIdOrderById(RESERVATION_ID)).thenReturn(List.of(item));
        when(reservationItemRepository.updateStatus(
                RESERVATION_ID,
                ReservationItemStatus.ACTIVE,
                ReservationItemStatus.CANCELLED
        )).thenReturn(1);

        ReservationResponse response = reservationService.cancel(USER_ID, RESERVATION_ID);

        assertEquals(ReservationStatus.CANCELLED, response.status());
        verify(eventSeatRepository).releaseReservedSeats(RESERVATION_ID);
        verify(outboxWriter).append(
                eq("RESERVATION"),
                eq(RESERVATION_ID),
                eq("RESERVATION_CANCELLED"),
                any()
        );
    }

    @Test
    void expireOneReleasesExpiredReservation() {
        Reservation reservation = reservation(NOW.minusSeconds(1));

        when(reservationRepository.findByIdForUpdate(RESERVATION_ID)).thenReturn(Optional.of(reservation));
        when(reservationItemRepository.updateStatus(
                RESERVATION_ID,
                ReservationItemStatus.ACTIVE,
                ReservationItemStatus.EXPIRED
        )).thenReturn(1);

        reservationService.expireOne(RESERVATION_ID);

        assertEquals(ReservationStatus.EXPIRED, reservation.getStatus());
        verify(eventSeatRepository).releaseReservedSeats(RESERVATION_ID);
        verify(outboxWriter).append(
                eq("RESERVATION"),
                eq(RESERVATION_ID),
                eq("RESERVATION_EXPIRED"),
                any()
        );
    }

    private Event event(int maxPerCustomer) {
        Event event = new Event();
        event.setId(EVENT_ID);
        event.setStatus(EventStatus.ON_SALE);
        event.setSaleStartAt(NOW.minusSeconds(3600));
        event.setSaleEndAt(NOW.plusSeconds(3600));
        event.setMaxPerCustomer(maxPerCustomer);
        return event;
    }

    private EventSeat seat(UUID seatId, Event event, long priceMinor) {
        TicketCategory category = new TicketCategory();
        category.setId(UUID.randomUUID());
        category.setName("General Admission");
        category.setCategoryCode(TicketCategoryCode.GENERAL_ADMISSION);
        category.setPriceMinor(priceMinor);

        EventSeat seat = new EventSeat();
        seat.setId(seatId);
        seat.setEvent(event);
        seat.setCategory(category);
        seat.setLabel("A-1");
        return seat;
    }

    private Reservation reservation(Instant expiresAt) {
        User user = new User();
        user.setId(USER_ID);

        Reservation reservation = new Reservation();
        reservation.setId(RESERVATION_ID);
        reservation.setUser(user);
        reservation.setEvent(event(6));
        reservation.setStatus(ReservationStatus.ACTIVE);
        reservation.setExpiresAt(expiresAt);
        reservation.setCreatedAt(NOW);
        return reservation;
    }

    private ReservationItem item(Reservation reservation, EventSeat seat) {
        ReservationItem item = new ReservationItem();
        item.setId(UUID.randomUUID());
        item.setReservation(reservation);
        item.setEventSeat(seat);
        item.setCategory(seat.getCategory());
        item.setPriceMinor(seat.getCategory().getPriceMinor());
        item.setStatus(ReservationItemStatus.ACTIVE);
        return item;
    }
}
