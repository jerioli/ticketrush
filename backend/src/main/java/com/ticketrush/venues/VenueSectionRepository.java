package com.ticketrush.venues;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface VenueSectionRepository extends JpaRepository<VenueSection, UUID> {

    List<VenueSection> findByVenueIdOrderByNameAsc(UUID venueId);
}
