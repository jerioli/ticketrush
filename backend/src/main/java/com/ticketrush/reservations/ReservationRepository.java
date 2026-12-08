package com.ticketrush.reservations;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ReservationRepository extends JpaRepository<Reservation, UUID> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select reservation from Reservation reservation where reservation.id = :id")
    Optional<Reservation> findByIdForUpdate(@Param("id") UUID id);

    @Query(value = """
            select id
              from reservations
             where status = 'ACTIVE'
               and expires_at <= now()
             order by expires_at
             limit :limit
               for update skip locked
            """, nativeQuery = true)
    List<UUID> findExpiredActiveIds(@Param("limit") int limit);
}
