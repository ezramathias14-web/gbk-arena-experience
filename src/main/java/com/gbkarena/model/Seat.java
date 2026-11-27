package com.gbkarena.model;

import jakarta.persistence.*;

@Entity
@Table(name = "seat",
        uniqueConstraints = @UniqueConstraint(columnNames = {"event_id", "section_id", "blockCode", "rowLabel", "seatNumber"}),
        indexes = @Index(name = "idx_seat_event_section", columnList = "event_id, section_id"))
public class Seat {

    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "seat_seq")
    @SequenceGenerator(name = "seat_seq", sequenceName = "seat_seq", allocationSize = 100)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "event_id")
    private Event event;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "section_id")
    private StadiumSection section;

    /** Contoh: "W2" (West blok 2). */
    @Column(nullable = false, length = 10)
    private String blockCode;

    @Column(nullable = false, length = 3)
    private String rowLabel;

    private int seatNumber;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 12)
    private SeatStatus status = SeatStatus.AVAILABLE;

    /** Optimistic locking: mencegah dua transaksi memesan kursi yang sama. */
    @Version
    private long version;

    protected Seat() { }

    public Seat(Event event, StadiumSection section, String blockCode, String rowLabel, int seatNumber) {
        this.event = event;
        this.section = section;
        this.blockCode = blockCode;
        this.rowLabel = rowLabel;
        this.seatNumber = seatNumber;
    }

    /** Label lengkap kursi, mis. "W2-C-14". */
    public String getLabel() { return blockCode + "-" + rowLabel + "-" + seatNumber; }

    public Long getId() { return id; }
    public Event getEvent() { return event; }
    public StadiumSection getSection() { return section; }
    public String getBlockCode() { return blockCode; }
    public String getRowLabel() { return rowLabel; }
    public int getSeatNumber() { return seatNumber; }
    public SeatStatus getStatus() { return status; }
    public void setStatus(SeatStatus status) { this.status = status; }
    public long getVersion() { return version; }
}
