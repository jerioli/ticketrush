package com.ticketrush.reservations;

import com.ticketrush.events.TicketCategory;
import com.ticketrush.seats.EventSeat;
import jakarta.persistence.*;

import java.util.UUID;

@Entity
@Table(name = "reservation_items")
public class ReservationItem {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "reservation_id", nullable = false)
    private Reservation reservation;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "event_seat_id", nullable = false)
    private EventSeat eventSeat;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "category_id", nullable = false)
    private TicketCategory category;

    @Column(name = "price_minor", nullable = false)
    private Long priceMinor;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private ReservationItemStatus status = ReservationItemStatus.ACTIVE;

    public ReservationItem() {}

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public Reservation getReservation() { return reservation; }
    public void setReservation(Reservation reservation) { this.reservation = reservation; }
    public EventSeat getEventSeat() { return eventSeat; }
    public void setEventSeat(EventSeat eventSeat) { this.eventSeat = eventSeat; }
    public TicketCategory getCategory() { return category; }
    public void setCategory(TicketCategory category) { this.category = category; }
    public Long getPriceMinor() { return priceMinor; }
    public void setPriceMinor(Long priceMinor) { this.priceMinor = priceMinor; }
    public ReservationItemStatus getStatus() { return status; }
    public void setStatus(ReservationItemStatus status) { this.status = status; }
}
