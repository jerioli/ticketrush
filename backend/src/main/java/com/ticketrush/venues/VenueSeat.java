package com.ticketrush.venues;

import jakarta.persistence.*;

import java.util.UUID;

@Entity
@Table(name = "venue_seats")
public class VenueSeat {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "section_id", nullable = false)
    private VenueSection section;

    @Column(name = "row_label", nullable = false, length = 20)
    private String rowLabel;

    @Column(name = "seat_number", nullable = false, length = 20)
    private String seatNumber;

    @Column(nullable = false, length = 40)
    private String label;

    @Column(name = "is_usable", nullable = false)
    private boolean usable = true;

    public VenueSeat() {}

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public VenueSection getSection() { return section; }
    public void setSection(VenueSection section) { this.section = section; }
    public String getRowLabel() { return rowLabel; }
    public void setRowLabel(String rowLabel) { this.rowLabel = rowLabel; }
    public String getSeatNumber() { return seatNumber; }
    public void setSeatNumber(String seatNumber) { this.seatNumber = seatNumber; }
    public String getLabel() { return label; }
    public void setLabel(String label) { this.label = label; }
    public boolean isUsable() { return usable; }
    public void setUsable(boolean usable) { this.usable = usable; }
}
