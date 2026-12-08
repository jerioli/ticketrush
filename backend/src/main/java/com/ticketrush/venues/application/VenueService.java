package com.ticketrush.venues.application;

import com.ticketrush.common.exception.ForbiddenOperationException;
import com.ticketrush.common.exception.ResourceNotFoundException;
import com.ticketrush.common.exception.SeatInventoryException;
import com.ticketrush.rbac.RoleName;
import com.ticketrush.users.User;
import com.ticketrush.users.UserRepository;
import com.ticketrush.venues.Venue;
import com.ticketrush.venues.VenueRepository;
import com.ticketrush.venues.VenueSeat;
import com.ticketrush.venues.VenueSeatRepository;
import com.ticketrush.venues.VenueSection;
import com.ticketrush.venues.VenueSectionRepository;
import com.ticketrush.venues.api.dto.SeatGenerationResponse;
import com.ticketrush.venues.api.dto.SectionRequest;
import com.ticketrush.venues.api.dto.SectionResponse;
import com.ticketrush.venues.api.dto.VenueRequest;
import com.ticketrush.venues.api.dto.VenueResponse;
import com.ticketrush.venues.api.dto.VenueSeatGenerationRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@Service
@Transactional
public class VenueService {

    private final VenueRepository venueRepository;
    private final VenueSectionRepository sectionRepository;
    private final VenueSeatRepository seatRepository;
    private final UserRepository userRepository;

    public VenueService(
            VenueRepository venueRepository,
            VenueSectionRepository sectionRepository,
            VenueSeatRepository seatRepository,
            UserRepository userRepository
    ) {
        this.venueRepository = venueRepository;
        this.sectionRepository = sectionRepository;
        this.seatRepository = seatRepository;
        this.userRepository = userRepository;
    }

    public VenueResponse create(UUID creatorId, VenueRequest request) {
        User creator = new User();
        creator.setId(creatorId);

        Venue venue = new Venue();
        venue.setName(request.name());
        venue.setAddress(request.address());
        venue.setCity(request.city());
        venue.setCountry(request.country());
        venue.setTimezone(request.timezone());
        venue.setCapacity(request.capacity());
        venue.setCreatedBy(creator);

        return toResponse(venueRepository.save(venue));
    }

    @Transactional(readOnly = true)
    public VenueResponse get(UUID venueId) {
        return toResponse(findVenue(venueId));
    }

    public SectionResponse addSection(UUID userId, UUID venueId, SectionRequest request) {
        Venue venue = findOwnedVenue(venueId, userId);
        VenueSection section = new VenueSection();
        section.setVenue(venue);
        section.setName(request.name());
        section.setDefaultCategory(request.defaultCategory());
        section.setRowsCount(request.rowsCount());
        section.setSeatsPerRow(request.seatsPerRow());
        return toSectionResponse(sectionRepository.save(section));
    }

    @Transactional(readOnly = true)
    public List<SectionResponse> listSections(UUID venueId) {
        findVenue(venueId);
        return sectionRepository.findByVenueIdOrderByNameAsc(venueId).stream()
                .map(this::toSectionResponse)
                .toList();
    }

    public SeatGenerationResponse generateSeats(
            UUID userId,
            UUID venueId,
            UUID sectionId,
            VenueSeatGenerationRequest request
    ) {
        Venue venue = findOwnedVenue(venueId, userId);
        VenueSection section = sectionRepository.findById(sectionId)
                .orElseThrow(() -> new ResourceNotFoundException("Venue section not found"));
        if (!section.getVenue().getId().equals(venue.getId())) {
            throw new ResourceNotFoundException("Venue section not found in this venue");
        }

        int requested = section.getRowsCount() * section.getSeatsPerRow();
        long existing = seatRepository.countBySectionVenueId(venueId);
        if (existing + requested > venue.getCapacity()) {
            throw new SeatInventoryException("Generated seats would exceed venue capacity");
        }

        Set<String> unusable = new HashSet<>(request.unusable());
        List<VenueSeat> seats = new ArrayList<>();
        int skipped = 0;
        for (int rowIndex = 0; rowIndex < section.getRowsCount(); rowIndex++) {
            String rowLabel = rowLabel(rowIndex);
            for (int seatNumber = 1; seatNumber <= section.getSeatsPerRow(); seatNumber++) {
                String number = String.valueOf(seatNumber);
                String label = rowLabel + "-" + number;
                if (unusable.contains(label)) {
                    skipped++;
                    continue;
                }
                VenueSeat seat = new VenueSeat();
                seat.setSection(section);
                seat.setRowLabel(rowLabel);
                seat.setSeatNumber(number);
                seat.setLabel(label);
                seat.setUsable(true);
                seats.add(seat);
            }
        }

        seatRepository.saveAll(seats);
        return new SeatGenerationResponse(seats.size(), skipped);
    }

    private Venue findVenue(UUID venueId) {
        return venueRepository.findById(venueId)
                .orElseThrow(() -> new ResourceNotFoundException("Venue not found"));
    }

    private Venue findOwnedVenue(UUID venueId, UUID userId) {
        Venue venue = findVenue(venueId);
        User currentUser = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        boolean isAdmin = currentUser.getRoles().stream()
                .anyMatch(role -> RoleName.ADMIN.name().equals(role.getName()));
        if (!venue.getCreatedBy().getId().equals(userId) && !isAdmin) {
            throw new ForbiddenOperationException("You do not manage this venue");
        }
        return venue;
    }

    private String rowLabel(int index) {
        StringBuilder label = new StringBuilder();
        int value = index;
        do {
            label.insert(0, (char) ('A' + value % 26));
            value = value / 26 - 1;
        } while (value >= 0);
        return label.toString();
    }

    private VenueResponse toResponse(Venue venue) {
        return new VenueResponse(
                venue.getId(),
                venue.getName(),
                venue.getAddress(),
                venue.getCity(),
                venue.getCountry(),
                venue.getTimezone(),
                venue.getCapacity(),
                venue.getCreatedAt()
        );
    }

    private SectionResponse toSectionResponse(VenueSection section) {
        return new SectionResponse(
                section.getId(),
                section.getName(),
                section.getDefaultCategory(),
                section.getRowsCount(),
                section.getSeatsPerRow()
        );
    }
}
