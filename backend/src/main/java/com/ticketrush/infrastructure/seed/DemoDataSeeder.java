package com.ticketrush.infrastructure.seed;

import com.ticketrush.events.Event;
import com.ticketrush.events.EventRepository;
import com.ticketrush.events.EventStatus;
import com.ticketrush.events.TicketCategory;
import com.ticketrush.events.TicketCategoryCode;
import com.ticketrush.events.TicketCategoryRepository;
import com.ticketrush.rbac.Role;
import com.ticketrush.rbac.RoleName;
import com.ticketrush.rbac.RoleRepository;
import com.ticketrush.seats.EventSeat;
import com.ticketrush.seats.EventSeatRepository;
import com.ticketrush.seats.SeatStatus;
import com.ticketrush.users.User;
import com.ticketrush.users.UserRepository;
import com.ticketrush.venues.Venue;
import com.ticketrush.venues.VenueRepository;
import com.ticketrush.venues.VenueSection;
import com.ticketrush.venues.VenueSectionRepository;
import com.ticketrush.venues.VenueSeat;
import com.ticketrush.venues.VenueSeatRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

@Component
@ConditionalOnProperty(name = "app.seed.enabled", havingValue = "true")
public class DemoDataSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DemoDataSeeder.class);
    private static final String DEMO_PASSWORD = "DemoPass123!";
    private static final String DEMO_EVENT_SLUG = "ticketrush-demo-night";

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final VenueRepository venueRepository;
    private final VenueSectionRepository sectionRepository;
    private final VenueSeatRepository venueSeatRepository;
    private final EventRepository eventRepository;
    private final TicketCategoryRepository categoryRepository;
    private final EventSeatRepository eventSeatRepository;
    private final PasswordEncoder passwordEncoder;
    private final Clock clock;

    public DemoDataSeeder(
            UserRepository userRepository,
            RoleRepository roleRepository,
            VenueRepository venueRepository,
            VenueSectionRepository sectionRepository,
            VenueSeatRepository venueSeatRepository,
            EventRepository eventRepository,
            TicketCategoryRepository categoryRepository,
            EventSeatRepository eventSeatRepository,
            PasswordEncoder passwordEncoder,
            Clock clock
    ) {
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.venueRepository = venueRepository;
        this.sectionRepository = sectionRepository;
        this.venueSeatRepository = venueSeatRepository;
        this.eventRepository = eventRepository;
        this.categoryRepository = categoryRepository;
        this.eventSeatRepository = eventSeatRepository;
        this.passwordEncoder = passwordEncoder;
        this.clock = clock;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        User organizer = ensureUser("organizer@ticketrush.local", "Demo Organizer", RoleName.ORGANIZER);
        ensureUser("customer@ticketrush.local", "Demo Customer", RoleName.CUSTOMER);
        if (eventRepository.findBySlug(DEMO_EVENT_SLUG).isPresent()) {
            return;
        }

        Venue venue = new Venue();
        venue.setName("Pulse Hall");
        venue.setAddress("100 Market Street");
        venue.setCity("San Francisco");
        venue.setCountry("US");
        venue.setTimezone("America/Los_Angeles");
        venue.setCapacity(72);
        venue.setCreatedBy(organizer);
        venue = venueRepository.save(venue);

        VenueSection vip = sectionRepository.save(section(venue, "VIP Balcony", TicketCategoryCode.VIP, 2, 6));
        VenueSection floor = sectionRepository.save(section(venue, "Main Floor", TicketCategoryCode.GENERAL_ADMISSION, 5, 12));
        List<VenueSeat> venueSeats = new ArrayList<>();
        venueSeats.addAll(seats(vip));
        venueSeats.addAll(seats(floor));
        venueSeatRepository.saveAll(venueSeats);

        Instant now = clock.instant();
        Event event = new Event();
        event.setOrganizer(organizer);
        event.setVenue(venue);
        event.setTitle("TicketRush Demo Night");
        event.setSlug(DEMO_EVENT_SLUG);
        event.setDescription("A seeded live event for the complete TicketRush booking flow.");
        event.setStartsAt(now.plus(Duration.ofDays(7)));
        event.setEndsAt(now.plus(Duration.ofDays(7)).plus(Duration.ofHours(3)));
        event.setSaleStartAt(now.minus(Duration.ofHours(1)));
        event.setSaleEndAt(now.plus(Duration.ofDays(6)));
        event.setStatus(EventStatus.ON_SALE);
        event.setMaxPerCustomer(6);
        event.setCurrency("USD");
        event.setWaitingRoomEnabled(false);
        event.setWaitingRoomCapacity(null);
        Event savedEvent = eventRepository.save(event);

        TicketCategory vipCategory = categoryRepository.save(category(savedEvent, "VIP", TicketCategoryCode.VIP, 12500L));
        TicketCategory generalCategory = categoryRepository.save(
                category(savedEvent, "General Admission", TicketCategoryCode.GENERAL_ADMISSION, 4500L)
        );

        List<EventSeat> eventSeats = venueSeats.stream().map(venueSeat -> {
            EventSeat eventSeat = new EventSeat();
            eventSeat.setEvent(savedEvent);
            eventSeat.setVenueSeat(venueSeat);
            eventSeat.setCategory(venueSeat.getSection().getId().equals(vip.getId()) ? vipCategory : generalCategory);
            eventSeat.setLabel(venueSeat.getLabel());
            eventSeat.setStatus(SeatStatus.AVAILABLE);
            return eventSeat;
        }).toList();
        eventSeatRepository.saveAll(eventSeats);
        log.info("Seeded demo event '{}' with {} seats.", savedEvent.getTitle(), eventSeats.size());
    }

    private User ensureUser(String email, String fullName, RoleName roleName) {
        return userRepository.findByEmail(email).orElseGet(() -> {
            Role role = roleRepository.findByName(roleName.name()).orElseThrow();
            User user = new User();
            user.setEmail(email);
            user.setFullName(fullName);
            user.setPasswordHash(passwordEncoder.encode(DEMO_PASSWORD));
            user.setRoles(Set.of(role));
            return userRepository.save(user);
        });
    }

    private VenueSection section(
            Venue venue,
            String name,
            TicketCategoryCode category,
            int rows,
            int seatsPerRow
    ) {
        VenueSection section = new VenueSection();
        section.setVenue(venue);
        section.setName(name);
        section.setDefaultCategory(category);
        section.setRowsCount(rows);
        section.setSeatsPerRow(seatsPerRow);
        return section;
    }

    private List<VenueSeat> seats(VenueSection section) {
        List<VenueSeat> seats = new ArrayList<>();
        for (int row = 0; row < section.getRowsCount(); row++) {
            String rowLabel = String.valueOf((char) ('A' + row));
            for (int number = 1; number <= section.getSeatsPerRow(); number++) {
                VenueSeat seat = new VenueSeat();
                seat.setSection(section);
                seat.setRowLabel(rowLabel);
                seat.setSeatNumber(String.valueOf(number));
                seat.setLabel(section.getName() + "-" + rowLabel + "-" + number);
                seat.setUsable(true);
                seats.add(seat);
            }
        }
        return seats;
    }

    private TicketCategory category(Event event, String name, TicketCategoryCode code, long priceMinor) {
        TicketCategory category = new TicketCategory();
        category.setEvent(event);
        category.setName(name);
        category.setCategoryCode(code);
        category.setPriceMinor(priceMinor);
        category.setCurrency("USD");
        return category;
    }
}
