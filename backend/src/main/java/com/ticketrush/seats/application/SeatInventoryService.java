package com.ticketrush.seats.application;

import com.ticketrush.common.exception.InvalidEventStateException;
import com.ticketrush.common.exception.ResourceNotFoundException;
import com.ticketrush.common.exception.SeatInventoryException;
import com.ticketrush.events.Event;
import com.ticketrush.events.EventStatus;
import com.ticketrush.events.TicketCategory;
import com.ticketrush.events.TicketCategoryCode;
import com.ticketrush.events.TicketCategoryRepository;
import com.ticketrush.events.api.dto.EventSeatGenerationRequest;
import com.ticketrush.events.api.dto.EventSeatGenerationResponse;
import com.ticketrush.events.application.EventAccessService;
import com.ticketrush.seats.EventSeat;
import com.ticketrush.seats.EventSeatRepository;
import com.ticketrush.seats.SeatStatus;
import com.ticketrush.seats.api.dto.SeatDto;
import com.ticketrush.seats.api.dto.SeatMapResponse;
import com.ticketrush.seats.api.dto.SeatSectionDto;
import com.ticketrush.venues.VenueSeat;
import com.ticketrush.venues.VenueSection;
import com.ticketrush.venues.VenueSectionRepository;
import com.ticketrush.venues.VenueSeatRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
@Transactional
public class SeatInventoryService {

    private final EventAccessService eventAccessService;
    private final TicketCategoryRepository categoryRepository;
    private final VenueSectionRepository sectionRepository;
    private final VenueSeatRepository venueSeatRepository;
    private final EventSeatRepository eventSeatRepository;
    private final Clock clock;

    public SeatInventoryService(
            EventAccessService eventAccessService,
            TicketCategoryRepository categoryRepository,
            VenueSectionRepository sectionRepository,
            VenueSeatRepository venueSeatRepository,
            EventSeatRepository eventSeatRepository,
            Clock clock
    ) {
        this.eventAccessService = eventAccessService;
        this.categoryRepository = categoryRepository;
        this.sectionRepository = sectionRepository;
        this.venueSeatRepository = venueSeatRepository;
        this.eventSeatRepository = eventSeatRepository;
        this.clock = clock;
    }

    public EventSeatGenerationResponse generate(UUID userId, UUID eventId, EventSeatGenerationRequest request) {
        Event event = eventAccessService.loadOwned(eventId, userId);
        if (event.getStatus() != EventStatus.DRAFT && event.getStatus() != EventStatus.PUBLISHED) {
            throw new InvalidEventStateException("Seat inventory can only be generated before the sale starts");
        }
        if (eventSeatRepository.existsByEventId(eventId)) {
            throw new SeatInventoryException("Seat inventory already exists for this event");
        }

        List<TicketCategory> categories = categoryRepository.findByEventIdOrderByCategoryCodeAscNameAsc(eventId);
        if (categories.isEmpty()) {
            throw new SeatInventoryException("At least one ticket category is required");
        }

        Map<UUID, UUID> assignmentBySection = new LinkedHashMap<>();
        for (var assignment : request.assignments()) {
            if (assignmentBySection.put(assignment.sectionId(), assignment.categoryId()) != null) {
                throw new SeatInventoryException("Duplicate category assignment for a section");
            }
        }

        Map<TicketCategoryCode, TicketCategory> categoryByCode = new EnumMap<>(TicketCategoryCode.class);
        categories.forEach(category -> categoryByCode.putIfAbsent(category.getCategoryCode(), category));

        List<EventSeat> generated = new ArrayList<>();
        int skipped = 0;
        List<VenueSection> sections = sectionRepository.findByVenueIdOrderByNameAsc(event.getVenue().getId());
        for (VenueSection section : sections) {
            TicketCategory category = resolveCategory(section, assignmentBySection, categoryByCode, categories);
            for (VenueSeat venueSeat : venueSeatRepository
                    .findBySection_IdOrderByRowLabelAscSeatNumberAsc(section.getId())) {
                if (!venueSeat.isUsable()) {
                    skipped++;
                    continue;
                }
                EventSeat seat = new EventSeat();
                seat.setEvent(event);
                seat.setVenueSeat(venueSeat);
                seat.setCategory(category);
                seat.setLabel(venueSeat.getLabel());
                seat.setStatus(SeatStatus.AVAILABLE);
                generated.add(seat);
            }
        }

        eventSeatRepository.saveAll(generated);
        return new EventSeatGenerationResponse(generated.size(), skipped);
    }

    @Transactional(readOnly = true)
    public SeatMapResponse getSeatMap(UUID eventId) {
        Event event = eventAccessService.load(eventId);
        List<EventSeat> seats = eventSeatRepository
                .findByEvent_IdOrderByVenueSeat_Section_NameAscVenueSeat_RowLabelAscVenueSeat_SeatNumberAsc(eventId);

        Map<UUID, List<SeatDto>> seatsBySection = new LinkedHashMap<>();
        int available = 0;
        for (EventSeat seat : seats) {
            VenueSeat venueSeat = seat.getVenueSeat();
            VenueSection section = venueSeat.getSection();
            SeatDto dto = new SeatDto(
                    seat.getId(),
                    seat.getLabel(),
                    section.getName(),
                    venueSeat.getRowLabel(),
                    venueSeat.getSeatNumber(),
                    seat.getCategory().getCategoryCode(),
                    seat.getCategory().getPriceMinor(),
                    seat.getStatus()
            );
            seatsBySection.computeIfAbsent(section.getId(), ignored -> new ArrayList<>()).add(dto);
            if (seat.getStatus() == SeatStatus.AVAILABLE) {
                available++;
            }
        }

        List<SeatSectionDto> sections = seatsBySection.entrySet().stream()
                .map(entry -> new SeatSectionDto(
                        entry.getKey(),
                        entry.getValue().isEmpty() ? "" : entry.getValue().getFirst().sectionName(),
                        entry.getValue()
                ))
                .toList();

        return new SeatMapResponse(
                event.getId(),
                event.getStatus(),
                clock.instant(),
                sections,
                seats.size(),
                available
        );
    }

    private TicketCategory resolveCategory(
            VenueSection section,
            Map<UUID, UUID> assignmentBySection,
            Map<TicketCategoryCode, TicketCategory> categoryByCode,
            List<TicketCategory> categories
    ) {
        UUID assignedId = assignmentBySection.get(section.getId());
        if (assignedId != null) {
            return categories.stream()
                    .filter(category -> category.getId().equals(assignedId))
                    .findFirst()
                    .orElseThrow(() -> new ResourceNotFoundException("Assigned ticket category not found"));
        }
        TicketCategory matching = categoryByCode.get(section.getDefaultCategory());
        if (matching != null) {
            return matching;
        }
        return categories.getFirst();
    }
}
