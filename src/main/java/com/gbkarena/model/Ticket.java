package com.gbkarena.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "ticket")
public class Ticket {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 32)
    private String ticketNumber;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "booking_id")
    private Booking booking;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "seat_id")
    private Seat seat;

    /** Isi yang di-encode ke dalam QR Code. */
    @Column(nullable = false, length = 300)
    private String qrPayload;

    @Column(nullable = false, length = 20)
    private String status = "VALID";

    private LocalDateTime issuedAt = LocalDateTime.now();

    protected Ticket() { }

    public Ticket(String ticketNumber, Booking booking, Seat seat, String qrPayload) {
        this.ticketNumber = ticketNumber;
        this.booking = booking;
        this.seat = seat;
        this.qrPayload = qrPayload;
    }

    public Long getId() { return id; }
    public String getTicketNumber() { return ticketNumber; }
    public Booking getBooking() { return booking; }
    public Seat getSeat() { return seat; }
    public String getQrPayload() { return qrPayload; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public LocalDateTime getIssuedAt() { return issuedAt; }
}
