package com.ticketrush.reservations;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

public interface ReservationItemRepository extends JpaRepository<ReservationItem, UUID> {

    List<ReservationItem> findByReservationIdOrderById(UUID reservationId);

    @Query("""
            select count(item.id)
              from ReservationItem item
             where item.reservation.user.id = :userId
               and item.reservation.event.id = :eventId
               and item.status in ('ACTIVE', 'CONFIRMED')
            """)
    long countLiveSeatsByUserAndEvent(@Param("userId") UUID userId, @Param("eventId") UUID eventId);

    @Modifying
    @Query("""
            update ReservationItem item
               set item.status = :toStatus
             where item.reservation.id = :reservationId
               and item.status = :fromStatus
            """)
    int updateStatus(
            @Param("reservationId") UUID reservationId,
            @Param("fromStatus") ReservationItemStatus fromStatus,
            @Param("toStatus") ReservationItemStatus toStatus
    );
}
