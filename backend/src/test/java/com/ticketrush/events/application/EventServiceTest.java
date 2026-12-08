package com.ticketrush.events.application;

import com.ticketrush.common.exception.InvalidEventStateException;
import com.ticketrush.common.exception.InvalidStatusTransitionException;
import com.ticketrush.common.exception.SeatInventoryException;
import com.ticketrush.events.Event;
import com.ticketrush.events.EventRepository;
import com.ticketrush.events.EventStatus;
import com.ticketrush.events.api.dto.EventRequest;
import com.ticketrush.events.api.dto.EventResponse;
import com.ticketrush.seats.EventSeatRepository;
import com.ticketrush.users.User;
import com.ticketrush.users.UserRepository;
import com.ticketrush.venues.Venue;
import com.ticketrush.venues.VenueRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class EventServiceTest {

    private static final Instant NOW = Instant.parse("2026-01-01T00:00:00Z");
    private static final UUID USER_ID = UUID.randomUUID();
    private static final UUID EVENT_ID = UUID.randomUUID();

    @Mock
    private EventRepository eventRepository;

    @Mock
    private EventAccessService eventAccessService;

    @Mock
    private VenueRepository venueRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private EventSeatRepository eventSeatRepository;

    private EventService eventService;

    @BeforeEach
    void setUp() {
        eventService = new EventService(
                eventRepository,
                eventAccessService,
                venueRepository,
                userRepository,
                eventSeatRepository,
                Clock.fixed(NOW, ZoneOffset.UTC)
        );
    }

    @Test
    void publishMovesDraftToPublished() {
        Event event = event(EventStatus.DRAFT);
        when(eventAccessService.loadOwned(EVENT_ID, USER_ID)).thenReturn(event);
        when(eventRepository.save(event)).thenReturn(event);

        EventResponse response = eventService.publish(USER_ID, EVENT_ID);

        assertEquals(EventStatus.PUBLISHED, response.status());
        assertEquals(EventStatus.PUBLISHED, event.getStatus());
    }

    @Test
    void startSaleRejectsPublishedEventWithoutInventory() {
        Event event = event(EventStatus.PUBLISHED);
        when(eventAccessService.loadOwned(EVENT_ID, USER_ID)).thenReturn(event);
        when(eventSeatRepository.existsByEventId(EVENT_ID)).thenReturn(false);

        assertThrows(
                SeatInventoryException.class,
                () -> eventService.startSale(USER_ID, EVENT_ID)
        );
    }

    @Test
    void startSaleRejectsInvalidTransitionEvenWithInventory() {
        Event event = event(EventStatus.DRAFT);
        when(eventAccessService.loadOwned(EVENT_ID, USER_ID)).thenReturn(event);
        when(eventSeatRepository.existsByEventId(EVENT_ID)).thenReturn(true);

        assertThrows(
                InvalidStatusTransitionException.class,
                () -> eventService.startSale(USER_ID, EVENT_ID)
        );
    }

    @Test
    void createRejectsSaleEndingAfterEventStarts() {
        EventRequest request = new EventRequest(
                "Concert",
                "concert-2026",
                "Live music",
                UUID.randomUUID(),
                NOW.plusSeconds(3600),
                NOW.plusSeconds(7200),
                NOW,
                NOW.plusSeconds(5400),
                6,
                "USD",
                false,
                null
        );

        assertThrows(
                InvalidEventStateException.class,
                () -> eventService.create(USER_ID, request)
        );
    }

    private Event event(EventStatus status) {
        User organizer = new User();
        organizer.setId(USER_ID);

        Venue venue = new Venue();
        venue.setId(UUID.randomUUID());
        venue.setName("Main Hall");

        Event event = new Event();
        event.setId(EVENT_ID);
        event.setOrganizer(organizer);
        event.setVenue(venue);
        event.setTitle("Concert");
        event.setSlug("concert-2026");
        event.setStatus(status);
        event.setStartsAt(NOW.plusSeconds(72000));
        event.setEndsAt(NOW.plusSeconds(75600));
        event.setSaleStartAt(NOW);
        event.setSaleEndAt(NOW.plusSeconds(36000));
        return event;
    }
}
