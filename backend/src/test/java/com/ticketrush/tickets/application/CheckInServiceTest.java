package com.ticketrush.tickets.application;

import com.ticketrush.common.exception.ForbiddenOperationException;
import com.ticketrush.events.Event;
import com.ticketrush.events.application.EventAccessService;
import com.ticketrush.infrastructure.outbox.OutboxWriter;
import com.ticketrush.reservations.ReservationItem;
import com.ticketrush.seats.EventSeat;
import com.ticketrush.tickets.Ticket;
import com.ticketrush.tickets.TicketRepository;
import com.ticketrush.tickets.TicketStatus;
import com.ticketrush.tickets.api.dto.TicketResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CheckInServiceTest {

    private static final Instant NOW = Instant.parse("2026-01-01T00:00:00Z");
    private static final UUID STAFF_ID = UUID.randomUUID();
    private static final UUID EVENT_ID = UUID.randomUUID();

    @Mock
    private TicketRepository ticketRepository;

    @Mock
    private EventAccessService eventAccessService;

    @Mock
    private OutboxWriter outboxWriter;

    private CheckInService checkInService;

    @BeforeEach
    void setUp() {
        checkInService = new CheckInService(
                ticketRepository,
                eventAccessService,
                outboxWriter,
                Clock.fixed(NOW, ZoneOffset.UTC)
        );
    }

    @Test
    void checkInMarksValidTicketCheckedIn() {
        Event event = event();
        Ticket ticket = ticket(TicketStatus.VALID, event);

        when(ticketRepository.findByCodeForUpdate(ticket.getCode())).thenReturn(Optional.of(ticket));
        when(eventAccessService.loadOwned(EVENT_ID, STAFF_ID)).thenReturn(event);

        TicketResponse response = checkInService.checkIn(STAFF_ID, ticket.getCode());

        assertEquals(TicketStatus.CHECKED_IN, response.status());
        assertEquals(NOW, ticket.getCheckedInAt());
        verify(outboxWriter).append(eq("TICKET"), eq(ticket.getId()), eq("TICKET_CHECKED_IN"), any());
    }

    @Test
    void checkInIsIdempotentForAlreadyCheckedInTicket() {
        Event event = event();
        Ticket ticket = ticket(TicketStatus.CHECKED_IN, event);

        when(ticketRepository.findByCodeForUpdate(ticket.getCode())).thenReturn(Optional.of(ticket));
        when(eventAccessService.loadOwned(EVENT_ID, STAFF_ID)).thenReturn(event);

        TicketResponse response = checkInService.checkIn(STAFF_ID, ticket.getCode());

        assertEquals(TicketStatus.CHECKED_IN, response.status());
        verifyNoInteractions(outboxWriter);
    }

    @Test
    void checkInRejectsUserWhoDoesNotManageEvent() {
        Event event = event();
        Ticket ticket = ticket(TicketStatus.VALID, event);

        when(ticketRepository.findByCodeForUpdate(ticket.getCode())).thenReturn(Optional.of(ticket));
        when(eventAccessService.loadOwned(EVENT_ID, STAFF_ID))
                .thenThrow(new ForbiddenOperationException("You do not manage this event"));

        assertThrows(
                ForbiddenOperationException.class,
                () -> checkInService.checkIn(STAFF_ID, ticket.getCode())
        );
        assertEquals(TicketStatus.VALID, ticket.getStatus());
    }

    private Event event() {
        Event event = new Event();
        event.setId(EVENT_ID);
        return event;
    }

    private Ticket ticket(TicketStatus status, Event event) {
        EventSeat seat = new EventSeat();
        seat.setId(UUID.randomUUID());
        seat.setLabel("A-1");

        ReservationItem item = new ReservationItem();
        item.setId(UUID.randomUUID());
        item.setEventSeat(seat);

        Ticket ticket = new Ticket();
        ticket.setId(UUID.randomUUID());
        ticket.setCode("TR-ABCDEFGHIJKL");
        ticket.setEvent(event);
        ticket.setReservationItem(item);
        ticket.setStatus(status);
        ticket.setIssuedAt(NOW);
        return ticket;
    }
}
