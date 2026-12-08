package com.ticketrush.venues.application;

import com.ticketrush.common.exception.SeatInventoryException;
import com.ticketrush.events.TicketCategoryCode;
import com.ticketrush.users.User;
import com.ticketrush.users.UserRepository;
import com.ticketrush.venues.Venue;
import com.ticketrush.venues.VenueRepository;
import com.ticketrush.venues.VenueSeat;
import com.ticketrush.venues.VenueSeatRepository;
import com.ticketrush.venues.VenueSection;
import com.ticketrush.venues.VenueSectionRepository;
import com.ticketrush.venues.api.dto.SeatGenerationResponse;
import com.ticketrush.venues.api.dto.VenueSeatGenerationRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class VenueServiceTest {

    private static final UUID USER_ID = UUID.randomUUID();
    private static final UUID VENUE_ID = UUID.randomUUID();
    private static final UUID SECTION_ID = UUID.randomUUID();

    @Mock
    private VenueRepository venueRepository;

    @Mock
    private VenueSectionRepository sectionRepository;

    @Mock
    private VenueSeatRepository seatRepository;

    @Mock
    private UserRepository userRepository;

    private VenueService venueService;

    @BeforeEach
    void setUp() {
        venueService = new VenueService(venueRepository, sectionRepository, seatRepository, userRepository);
    }

    @Test
    void generateSeatsCreatesExpectedRowsAndNumbers() {
        Venue venue = venue(10);
        VenueSection section = section(venue, 2, 2);
        mockOwnership(venue, section, 0);

        SeatGenerationResponse response = venueService.generateSeats(
                USER_ID,
                VENUE_ID,
                SECTION_ID,
                new VenueSeatGenerationRequest(List.of("B-2"))
        );

        assertEquals(3, response.created());
        assertEquals(1, response.skipped());
        ArgumentCaptor<List<VenueSeat>> captor = ArgumentCaptor.forClass(List.class);
        verify(seatRepository).saveAll(captor.capture());
        assertEquals(List.of("A-1", "A-2", "B-1"), captor.getValue().stream().map(VenueSeat::getLabel).toList());
    }

    @Test
    void generateSeatsRejectsCapacityOverflow() {
        Venue venue = venue(10);
        VenueSection section = section(venue, 2, 2);
        mockOwnership(venue, section, 9);

        assertThrows(
                SeatInventoryException.class,
                () -> venueService.generateSeats(
                        USER_ID,
                        VENUE_ID,
                        SECTION_ID,
                        new VenueSeatGenerationRequest(List.of())
                )
        );
    }

    private void mockOwnership(Venue venue, VenueSection section, long existingSeats) {
        when(venueRepository.findById(VENUE_ID)).thenReturn(Optional.of(venue));
        when(userRepository.findById(USER_ID)).thenReturn(Optional.of(user()));
        when(sectionRepository.findById(SECTION_ID)).thenReturn(Optional.of(section));
        when(seatRepository.countBySectionVenueId(VENUE_ID)).thenReturn(existingSeats);
    }

    private User user() {
        User user = new User();
        user.setId(USER_ID);
        return user;
    }

    private Venue venue(int capacity) {
        Venue venue = new Venue();
        venue.setId(VENUE_ID);
        venue.setCapacity(capacity);
        venue.setCreatedBy(user());
        return venue;
    }

    private VenueSection section(Venue venue, int rows, int seatsPerRow) {
        VenueSection section = new VenueSection();
        section.setId(SECTION_ID);
        section.setVenue(venue);
        section.setName("Orchestra");
        section.setDefaultCategory(TicketCategoryCode.REGULAR);
        section.setRowsCount(rows);
        section.setSeatsPerRow(seatsPerRow);
        return section;
    }
}
