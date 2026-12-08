package com.ticketrush.payments.application;

import com.ticketrush.common.exception.InvalidReservationStateException;
import com.ticketrush.events.Event;
import com.ticketrush.events.TicketCategory;
import com.ticketrush.events.TicketCategoryCode;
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
import com.ticketrush.seats.EventSeat;
import com.ticketrush.seats.EventSeatRepository;
import com.ticketrush.tickets.TicketRepository;
import com.ticketrush.users.User;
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
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PaymentServiceTest {

    private static final Instant NOW = Instant.parse("2026-01-01T00:00:00Z");
    private static final UUID USER_ID = UUID.randomUUID();
    private static final UUID EVENT_ID = UUID.randomUUID();
    private static final UUID RESERVATION_ID = UUID.randomUUID();
    private static final UUID PAYMENT_ID = UUID.randomUUID();

    @Mock
    private PaymentRepository paymentRepository;

    @Mock
    private ReservationRepository reservationRepository;

    @Mock
    private ReservationItemRepository reservationItemRepository;

    @Mock
    private EventSeatRepository eventSeatRepository;

    @Mock
    private TicketRepository ticketRepository;

    @Mock
    private PaymentProvider paymentProvider;

    @Mock
    private OutboxWriter outboxWriter;

    private PaymentService paymentService;

    @BeforeEach
    void setUp() {
        paymentService = new PaymentService(
                paymentRepository,
                reservationRepository,
                reservationItemRepository,
                eventSeatRepository,
                ticketRepository,
                paymentProvider,
                outboxWriter,
                Clock.fixed(NOW, ZoneOffset.UTC)
        );
    }

    @Test
    void confirmCreatesPaymentTicketsAndMarksSeatsSold() {
        Reservation reservation = reservation(ReservationStatus.ACTIVE, NOW.plusSeconds(300));
        ReservationItem item = item(reservation);

        when(reservationRepository.findByIdForUpdate(RESERVATION_ID)).thenReturn(Optional.of(reservation));
        when(reservationItemRepository.findByReservationIdOrderById(RESERVATION_ID)).thenReturn(List.of(item));
        when(paymentProvider.charge(eq(RESERVATION_ID), anyLong(), eq("USD"), eq("idem-1")))
                .thenReturn(new PaymentResult("MOCK", "mock_" + RESERVATION_ID, "SUCCEEDED"));
        when(paymentRepository.saveAndFlush(any(Payment.class))).thenAnswer(invocation -> {
            Payment payment = invocation.getArgument(0);
            payment.setId(PAYMENT_ID);
            return payment;
        });

        PaymentResponse response = paymentService.confirm(USER_ID, RESERVATION_ID, "idem-1");

        assertEquals(ReservationStatus.CONFIRMED, reservation.getStatus());
        assertEquals(PAYMENT_ID, response.id());
        assertEquals(PaymentStatus.SUCCEEDED, response.status());
        assertEquals(1500L, response.amountMinor());
        assertEquals(1, response.tickets().size());
        verify(eventSeatRepository).sellReservedSeats(RESERVATION_ID);
        verify(outboxWriter).append(
                eq("RESERVATION"),
                eq(RESERVATION_ID),
                eq("RESERVATION_CONFIRMED"),
                any()
        );
        verify(outboxWriter).append(
                eq("RESERVATION"),
                eq(RESERVATION_ID),
                eq("TICKETS_ISSUED"),
                any()
        );
    }

    @Test
    void confirmRejectsExpiredReservation() {
        Reservation reservation = reservation(ReservationStatus.ACTIVE, NOW.minusSeconds(1));
        when(reservationRepository.findByIdForUpdate(RESERVATION_ID)).thenReturn(Optional.of(reservation));

        assertThrows(
                InvalidReservationStateException.class,
                () -> paymentService.confirm(USER_ID, RESERVATION_ID, "idem-1")
        );
        verifyNoInteractions(paymentProvider);
    }

    @Test
    void confirmReturnsExistingPaymentForConfirmedReservation() {
        Reservation reservation = reservation(ReservationStatus.CONFIRMED, NOW.plusSeconds(300));
        Payment payment = payment(reservation);
        when(reservationRepository.findByIdForUpdate(RESERVATION_ID)).thenReturn(Optional.of(reservation));
        when(paymentRepository.findByReservationId(RESERVATION_ID)).thenReturn(Optional.of(payment));
        when(ticketRepository.findByReservationItemReservationIdOrderById(RESERVATION_ID)).thenReturn(List.of());

        PaymentResponse response = paymentService.confirm(USER_ID, RESERVATION_ID, "idem-2");

        assertEquals(PAYMENT_ID, response.id());
        assertEquals(PaymentStatus.SUCCEEDED, response.status());
        verifyNoInteractions(paymentProvider);
    }

    private Reservation reservation(ReservationStatus status, Instant expiresAt) {
        User user = new User();
        user.setId(USER_ID);

        Event event = new Event();
        event.setId(EVENT_ID);
        event.setCurrency("USD");

        Reservation reservation = new Reservation();
        reservation.setId(RESERVATION_ID);
        reservation.setUser(user);
        reservation.setEvent(event);
        reservation.setStatus(status);
        reservation.setExpiresAt(expiresAt);
        return reservation;
    }

    private ReservationItem item(Reservation reservation) {
        TicketCategory category = new TicketCategory();
        category.setId(UUID.randomUUID());
        category.setName("General Admission");
        category.setCategoryCode(TicketCategoryCode.GENERAL_ADMISSION);
        category.setPriceMinor(1500L);

        EventSeat seat = new EventSeat();
        seat.setId(UUID.randomUUID());
        seat.setEvent(reservation.getEvent());
        seat.setCategory(category);
        seat.setLabel("A-1");

        ReservationItem item = new ReservationItem();
        item.setId(UUID.randomUUID());
        item.setReservation(reservation);
        item.setEventSeat(seat);
        item.setCategory(category);
        item.setPriceMinor(category.getPriceMinor());
        item.setStatus(ReservationItemStatus.ACTIVE);
        return item;
    }

    private Payment payment(Reservation reservation) {
        Payment payment = new Payment();
        payment.setId(PAYMENT_ID);
        payment.setReservation(reservation);
        payment.setProvider("MOCK");
        payment.setProviderPaymentId("mock_" + RESERVATION_ID);
        payment.setAmountMinor(1500L);
        payment.setCurrency("USD");
        payment.setStatus(PaymentStatus.SUCCEEDED);
        return payment;
    }
}
