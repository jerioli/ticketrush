package com.ticketrush.venues;

import com.ticketrush.events.TicketCategoryCode;
import jakarta.persistence.*;

import java.util.UUID;

@Entity
@Table(name = "venue_sections")
public class VenueSection {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "venue_id", nullable = false)
    private Venue venue;

    @Column(nullable = false, length = 120)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(name = "default_category", nullable = false, length = 32)
    private TicketCategoryCode defaultCategory = TicketCategoryCode.REGULAR;

    @Column(name = "rows_count", nullable = false)
    private Integer rowsCount;

    @Column(name = "seats_per_row", nullable = false)
    private Integer seatsPerRow;

    public VenueSection() {}

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public Venue getVenue() { return venue; }
    public void setVenue(Venue venue) { this.venue = venue; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public TicketCategoryCode getDefaultCategory() { return defaultCategory; }
    public void setDefaultCategory(TicketCategoryCode defaultCategory) { this.defaultCategory = defaultCategory; }
    public Integer getRowsCount() { return rowsCount; }
    public void setRowsCount(Integer rowsCount) { this.rowsCount = rowsCount; }
    public Integer getSeatsPerRow() { return seatsPerRow; }
    public void setSeatsPerRow(Integer seatsPerRow) { this.seatsPerRow = seatsPerRow; }
}
