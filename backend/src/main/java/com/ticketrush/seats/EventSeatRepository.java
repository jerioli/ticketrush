package com.ticketrush.seats;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

public interface EventSeatRepository extends JpaRepository<EventSeat, UUID> {

    List<EventSeat> findByEvent_IdOrderByVenueSeat_Section_NameAscVenueSeat_RowLabelAscVenueSeat_SeatNumberAsc(UUID eventId);

    long countByEventId(UUID eventId);

    long countByEventIdAndStatus(UUID eventId, SeatStatus status);

    boolean existsByEventId(UUID eventId);

    @Modifying
    @Query(value = """
            update event_seats
               set status = 'RESERVED',
                   current_reservation_id = :reservationId,
                   version = version + 1
             where id = :seatId
               and event_id = :eventId
               and status = 'AVAILABLE'
            """, nativeQuery = true)
    int reserveSeat(
            @Param("seatId") UUID seatId,
            @Param("eventId") UUID eventId,
            @Param("reservationId") UUID reservationId
    );

    @Modifying
    @Query(value = """
            update event_seats
               set status = 'AVAILABLE',
                   current_reservation_id = null,
                   version = version + 1
             where current_reservation_id = :reservationId
               and status = 'RESERVED'
            """, nativeQuery = true)
    int releaseReservedSeats(@Param("reservationId") UUID reservationId);

    @Modifying
    @Query(value = """
            update event_seats
               set status = 'SOLD',
                   version = version + 1
             where current_reservation_id = :reservationId
               and status = 'RESERVED'
            """, nativeQuery = true)
    int sellReservedSeats(@Param("reservationId") UUID reservationId);
}
