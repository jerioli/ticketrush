package com.ticketrush.venues;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface VenueSeatRepository extends JpaRepository<VenueSeat, UUID> {

    List<VenueSeat> findBySection_Venue_IdOrderBySection_NameAscRowLabelAscSeatNumberAsc(UUID venueId);

    List<VenueSeat> findBySection_IdOrderByRowLabelAscSeatNumberAsc(UUID sectionId);

    long countBySectionVenueId(UUID venueId);
}
