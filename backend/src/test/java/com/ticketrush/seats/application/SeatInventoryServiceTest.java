package com.ticketrush.seats.application;

import com.ticketrush.events.Event;
import com.ticketrush.events.EventStatus;
import com.ticketrush.events.TicketCategory;
import com.ticketrush.events.TicketCategoryCode;
import com.ticketrush.events.TicketCategoryRepository;
import com.ticketrush.events.api.dto.EventSeatGenerationRequest;
import com.ticketrush.events.api.dto.EventSeatGenerationResponse;
import com.ticketrush.events.api.dto.SectionCategoryRequest;
import com.ticketrush.events.application.EventAccessService;
import com.ticketrush.seats.EventSeat;
import com.ticketrush.seats.EventSeatRepository;
import com.ticketrush.seats.SeatStatus;
import com.ticketrush.venues.Venue;
import com.ticketrush.venues.VenueSeat;
import com.ticketrush.venues.VenueSection;
import com.ticketrush.venues.VenueSectionRepository;
import com.ticketrush.venues.VenueSeatRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SeatInventoryServiceTest {

    private static final UUID USER_ID = UUID.randomUUID();
    private static final UUID EVENT_ID = UUID.randomUUID();
    private static final UUID SECTION_ID = UUID.randomUUID();
    private static final UUID CATEGORY_ID = UUID.randomUUID();

    @Mock
    private EventAccessService eventAccessService;

    @Mock
    private TicketCategoryRepository categoryRepository;

    @Mock
    private VenueSectionRepository sectionRepository;

    @Mock
    private VenueSeatRepository venueSeatRepository;

    @Mock
    private EventSeatRepository eventSeatRepository;

    private SeatInventoryService service;

    @BeforeEach
    void setUp() {
        service = new SeatInventoryService(
                eventAccessService,
                categoryRepository,
                sectionRepository,
                venueSeatRepository,
                eventSeatRepository,
                Clock.fixed(Instant.parse("2026-01-01T00:00:00Z"), ZoneOffset.UTC)
        );
    }

    @Test
    void generateCreatesEventSeatsFromPhysicalSeats() {
        Venue venue = new Venue();
        venue.setId(UUID.randomUUID());

        Event event = new Event();
        event.setId(EVENT_ID);
        event.setVenue(venue);
        event.setStatus(EventStatus.DRAFT);

        TicketCategory category = new TicketCategory();
        category.setId(CATEGORY_ID);
        category.setCategoryCode(TicketCategoryCode.REGULAR);

        VenueSection section = new VenueSection();
        section.setId(SECTION_ID);
        section.setVenue(venue);
        section.setDefaultCategory(TicketCategoryCode.REGULAR);

        VenueSeat physicalSeat = new VenueSeat();
        physicalSeat.setSection(section);
        physicalSeat.setLabel("A-1");
        physicalSeat.setUsable(true);

        when(eventAccessService.loadOwned(EVENT_ID, USER_ID)).thenReturn(event);
        when(eventSeatRepository.existsByEventId(EVENT_ID)).thenReturn(false);
        when(categoryRepository.findByEventIdOrderByCategoryCodeAscNameAsc(EVENT_ID)).thenReturn(List.of(category));
        when(sectionRepository.findByVenueIdOrderByNameAsc(venue.getId())).thenReturn(List.of(section));
        when(venueSeatRepository.findBySection_IdOrderByRowLabelAscSeatNumberAsc(SECTION_ID))
                .thenReturn(List.of(physicalSeat));

        EventSeatGenerationResponse response = service.generate(
                USER_ID,
                EVENT_ID,
                new EventSeatGenerationRequest(List.of(new SectionCategoryRequest(SECTION_ID, CATEGORY_ID)))
        );

        assertEquals(1, response.created());
        ArgumentCaptor<List<EventSeat>> captor = ArgumentCaptor.forClass(List.class);
        verify(eventSeatRepository).saveAll(captor.capture());
        EventSeat generated = captor.getValue().getFirst();
        assertEquals("A-1", generated.getLabel());
        assertEquals(SeatStatus.AVAILABLE, generated.getStatus());
        assertEquals(CATEGORY_ID, generated.getCategory().getId());
    }
}
