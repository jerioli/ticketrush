package com.ticketrush.events;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface TicketCategoryRepository extends JpaRepository<TicketCategory, UUID> {

    List<TicketCategory> findByEventIdOrderByCategoryCodeAscNameAsc(UUID eventId);

    Optional<TicketCategory> findByIdAndEventId(UUID id, UUID eventId);

    boolean existsByEventId(UUID eventId);

    boolean existsByEventIdAndName(UUID eventId, String name);
}
