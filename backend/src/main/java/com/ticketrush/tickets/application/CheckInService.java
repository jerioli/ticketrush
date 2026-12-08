package com.ticketrush.tickets.application;

import com.ticketrush.common.exception.InvalidTicketStateException;
import com.ticketrush.common.exception.ResourceNotFoundException;
import com.ticketrush.events.application.EventAccessService;
import com.ticketrush.infrastructure.outbox.OutboxWriter;
import com.ticketrush.tickets.Ticket;
import com.ticketrush.tickets.TicketRepository;
import com.ticketrush.tickets.TicketStatus;
import com.ticketrush.tickets.api.dto.TicketResponse;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.util.Map;
import java.util.UUID;

@Service
@Transactional
public class CheckInService {

    private final TicketRepository ticketRepository;
    private final EventAccessService eventAccessService;
    private final OutboxWriter outboxWriter;
    private final Clock clock;

    public CheckInService(
            TicketRepository ticketRepository,
            EventAccessService eventAccessService,
            OutboxWriter outboxWriter,
            Clock clock
    ) {
        this.ticketRepository = ticketRepository;
        this.eventAccessService = eventAccessService;
        this.outboxWriter = outboxWriter;
        this.clock = clock;
    }

    public TicketResponse checkIn(UUID staffUserId, String code) {
        Ticket ticket = ticketRepository.findByCodeForUpdate(code)
                .orElseThrow(() -> new ResourceNotFoundException("Ticket not found"));
        eventAccessService.loadOwned(ticket.getEvent().getId(), staffUserId);

        if (ticket.getStatus() == TicketStatus.CHECKED_IN) {
            return toResponse(ticket);
        }
        if (ticket.getStatus() != TicketStatus.VALID) {
            throw new InvalidTicketStateException("Ticket cannot be checked in");
        }

        ticket.setStatus(TicketStatus.CHECKED_IN);
        ticket.setCheckedInAt(clock.instant());
        outboxWriter.append(
                "TICKET",
                ticket.getId(),
                "TICKET_CHECKED_IN",
                Map.of(
                        "ticketId", ticket.getId(),
                        "eventId", ticket.getEvent().getId(),
                        "code", ticket.getCode()
                )
        );
        return toResponse(ticket);
    }

    private TicketResponse toResponse(Ticket ticket) {
        return new TicketResponse(
                ticket.getId(),
                ticket.getCode(),
                ticket.getEvent().getId(),
                ticket.getReservationItem().getEventSeat().getLabel(),
                ticket.getStatus()
        );
    }
}
