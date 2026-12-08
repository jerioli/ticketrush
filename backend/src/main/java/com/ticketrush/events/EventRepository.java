package com.ticketrush.events;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface EventRepository extends JpaRepository<Event, UUID> {

    Optional<Event> findBySlug(String slug);

    List<Event> findByOrganizerIdOrderByStartsAtDesc(UUID organizerId);

    @Query("""
            select event from Event event
            where event.status in :statuses
              and event.saleStartAt <= :now
              and event.saleEndAt > :now
            order by event.startsAt asc, event.title asc
            """)
    Page<Event> findDiscoverable(
            @Param("statuses") Collection<EventStatus> statuses,
            @Param("now") Instant now,
            Pageable pageable
    );
}
