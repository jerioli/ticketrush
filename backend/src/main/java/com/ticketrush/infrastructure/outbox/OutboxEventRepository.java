package com.ticketrush.infrastructure.outbox;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface OutboxEventRepository extends JpaRepository<OutboxEvent, UUID> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select event from OutboxEvent event where event.id = :id")
    Optional<OutboxEvent> findByIdForUpdate(@Param("id") UUID id);

    @Query(value = """
            select id
              from outbox_events
             where status in ('PENDING', 'PROCESSING', 'FAILED')
               and available_at <= now()
             order by available_at
             limit :limit
               for update skip locked
            """, nativeQuery = true)
    List<UUID> findPendingIds(@Param("limit") int limit);
}
