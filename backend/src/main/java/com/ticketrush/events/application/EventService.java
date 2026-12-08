package com.ticketrush.events.application;

import com.ticketrush.common.exception.InvalidEventStateException;
import com.ticketrush.common.exception.InvalidStatusTransitionException;
import com.ticketrush.common.exception.ResourceNotFoundException;
import com.ticketrush.common.exception.SeatInventoryException;
import com.ticketrush.events.Event;
import com.ticketrush.events.EventRepository;
import com.ticketrush.events.EventStatus;
import com.ticketrush.events.api.dto.EventRequest;
import com.ticketrush.events.api.dto.EventResponse;
import com.ticketrush.seats.EventSeatRepository;
import com.ticketrush.users.UserRepository;
import com.ticketrush.venues.Venue;
import com.ticketrush.venues.VenueRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Service
@Transactional
public class EventService {

    private static final Map<EventStatus, Set<EventStatus>> ALLOWED_TRANSITIONS = Map.of(
            EventStatus.DRAFT, EnumSet.of(EventStatus.PUBLISHED, EventStatus.CANCELLED),
            EventStatus.PUBLISHED, EnumSet.of(EventStatus.ON_SALE, EventStatus.CANCELLED),
            EventStatus.ON_SALE, EnumSet.of(EventStatus.SOLD_OUT, EventStatus.COMPLETED, EventStatus.CANCELLED),
            EventStatus.SOLD_OUT, EnumSet.of(EventStatus.ON_SALE, EventStatus.COMPLETED, EventStatus.CANCELLED),
            EventStatus.COMPLETED, EnumSet.noneOf(EventStatus.class),
            EventStatus.CANCELLED, EnumSet.noneOf(EventStatus.class)
    );

    private final EventRepository eventRepository;
    private final EventAccessService eventAccessService;
    private final VenueRepository venueRepository;
    private final UserRepository userRepository;
    private final EventSeatRepository eventSeatRepository;
    private final Clock clock;

    public EventService(
            EventRepository eventRepository,
            EventAccessService eventAccessService,
            VenueRepository venueRepository,
            UserRepository userRepository,
            EventSeatRepository eventSeatRepository,
            Clock clock
    ) {
        this.eventRepository = eventRepository;
        this.eventAccessService = eventAccessService;
        this.venueRepository = venueRepository;
        this.userRepository = userRepository;
        this.eventSeatRepository = eventSeatRepository;
        this.clock = clock;
    }

    public EventResponse create(UUID organizerId, EventRequest request) {
        validateRequest(request);
        Venue venue = venueRepository.findById(request.venueId())
                .orElseThrow(() -> new ResourceNotFoundException("Venue not found"));

        Event event = new Event();
        applyRequest(event, request, venue);
        event.setOrganizer(userRepository.getReferenceById(organizerId));
        event.setStatus(EventStatus.DRAFT);

        return toResponse(eventRepository.save(event));
    }

    public EventResponse update(UUID organizerId, UUID eventId, EventRequest request) {
        Event event = eventAccessService.loadOwned(eventId, organizerId);
        if (event.getStatus() != EventStatus.DRAFT && event.getStatus() != EventStatus.PUBLISHED) {
            throw new InvalidEventStateException("Only draft or published events can be edited");
        }
        validateRequest(request);
        Venue venue = venueRepository.findById(request.venueId())
                .orElseThrow(() -> new ResourceNotFoundException("Venue not found"));
        applyRequest(event, request, venue);
        return toResponse(eventRepository.save(event));
    }

    public EventResponse publish(UUID organizerId, UUID eventId) {
        Event event = eventAccessService.loadOwned(eventId, organizerId);
        transition(event, EventStatus.PUBLISHED);
        return toResponse(eventRepository.save(event));
    }

    public EventResponse startSale(UUID organizerId, UUID eventId) {
        Event event = eventAccessService.loadOwned(eventId, organizerId);
        if (!eventSeatRepository.existsByEventId(eventId)) {
            throw new SeatInventoryException("Event must have seat inventory before sale starts");
        }
        if (clock.instant().isAfter(event.getSaleEndAt())) {
            throw new InvalidEventStateException("Sale window has already ended");
        }
        transition(event, EventStatus.ON_SALE);
        return toResponse(eventRepository.save(event));
    }

    public EventResponse cancel(UUID organizerId, UUID eventId) {
        Event event = eventAccessService.loadOwned(eventId, organizerId);
        transition(event, EventStatus.CANCELLED);
        return toResponse(eventRepository.save(event));
    }

    @Transactional(readOnly = true)
    public EventResponse get(UUID eventId) {
        return toResponse(eventAccessService.load(eventId));
    }

    @Transactional(readOnly = true)
    public Page<EventResponse> discover(Pageable pageable) {
        return eventRepository.findDiscoverable(
                List.of(EventStatus.ON_SALE, EventStatus.SOLD_OUT),
                clock.instant(),
                pageable
        ).map(this::toResponse);
    }

    @Transactional(readOnly = true)
    public List<EventResponse> listForOrganizer(UUID organizerId) {
        return eventRepository.findByOrganizerIdOrderByStartsAtDesc(organizerId).stream()
                .map(this::toResponse)
                .toList();
    }

    private void transition(Event event, EventStatus target) {
        EventStatus current = event.getStatus();
        if (!ALLOWED_TRANSITIONS.getOrDefault(current, Set.of()).contains(target)) {
            throw new InvalidStatusTransitionException(current.name(), target.name());
        }
        event.setStatus(target);
    }

    private void applyRequest(Event event, EventRequest request, Venue venue) {
        event.setTitle(request.title());
        event.setSlug(request.slug());
        event.setDescription(request.description());
        event.setVenue(venue);
        event.setStartsAt(request.startsAt());
        event.setEndsAt(request.endsAt());
        event.setSaleStartAt(request.saleStartAt());
        event.setSaleEndAt(request.saleEndAt());
        event.setMaxPerCustomer(request.maxPerCustomer());
        event.setCurrency(request.currency());
        event.setWaitingRoomEnabled(request.waitingRoomEnabled());
        event.setWaitingRoomCapacity(request.waitingRoomCapacity());
    }

    private void validateRequest(EventRequest request) {
        if (!request.startsAt().isBefore(request.endsAt())) {
            throw new InvalidEventStateException("Event start must be before event end");
        }
        if (!request.saleStartAt().isBefore(request.saleEndAt())) {
            throw new InvalidEventStateException("Sale start must be before sale end");
        }
        if (!request.saleEndAt().isBefore(request.startsAt())) {
            throw new InvalidEventStateException("Ticket sales must end before the event starts");
        }
        if (request.waitingRoomEnabled() && request.waitingRoomCapacity() == null) {
            throw new InvalidEventStateException("Waiting room capacity is required when the waiting room is enabled");
        }
    }

    private EventResponse toResponse(Event event) {
        return new EventResponse(
                event.getId(),
                event.getTitle(),
                event.getSlug(),
                event.getDescription(),
                event.getBannerUrl(),
                event.getVenue().getId(),
                event.getVenue().getName(),
                event.getStartsAt(),
                event.getEndsAt(),
                event.getSaleStartAt(),
                event.getSaleEndAt(),
                event.getStatus(),
                event.getMaxPerCustomer(),
                event.getCurrency(),
                event.isWaitingRoomEnabled(),
                event.getWaitingRoomCapacity(),
                event.getCreatedAt()
        );
    }
}
