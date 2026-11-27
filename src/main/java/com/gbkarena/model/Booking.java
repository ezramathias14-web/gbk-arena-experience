package com.gbkarena.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "booking")
public class Booking {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 20)
    private String bookingCode;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id")
    private User user;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "event_id")
    private Event event;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "section_id")
    private StadiumSection section;

    @ManyToMany(fetch = FetchType.LAZY)
    @JoinTable(name = "booking_seat",
            joinColumns = @JoinColumn(name = "booking_id"),
            inverseJoinColumns = @JoinColumn(name = "seat_id"))
    @OrderBy("blockCode ASC, rowLabel ASC, seatNumber ASC")
    private List<Seat> seats = new ArrayList<>();

    @OneToMany(mappedBy = "booking", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id ASC")
    private List<Ticket> tickets = new ArrayList<>();

    private int quantity;
    private long pricePerTicket;
    private long subtotal;
    private long serviceFee;
    private long totalAmount;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 12)
    private BookingStatus status = BookingStatus.PENDING;

    @Column(length = 30)
    private String paymentMethod;

    private LocalDateTime createdAt = LocalDateTime.now();
    private LocalDateTime expiresAt;
    private LocalDateTime paidAt;

    protected Booking() { }

    public Booking(String bookingCode, Event event, StadiumSection section, List<Seat> seats) {
        this.bookingCode = bookingCode;
        this.event = event;
        this.section = section;
        this.seats = new ArrayList<>(seats);
        this.quantity = seats.size();
    }

    public boolean isPending() { return status == BookingStatus.PENDING; }
    public boolean isPaid() { return status == BookingStatus.PAID; }

    public String getSeatLabels() {
        return String.join(", ", seats.stream().map(Seat::getLabel).toList());
    }

    /** Daftar blok unik, mis. "W1, W2". */
    public String getBlockLabels() {
        return String.join(", ", seats.stream().map(Seat::getBlockCode).distinct().toList());
    }

    public Long getId() { return id; }
    public String getBookingCode() { return bookingCode; }
    public User getUser() { return user; }
    public void setUser(User user) { this.user = user; }
    public Event getEvent() { return event; }
    public StadiumSection getSection() { return section; }
    public List<Seat> getSeats() { return seats; }
    public List<Ticket> getTickets() { return tickets; }
    public int getQuantity() { return quantity; }
    public long getPricePerTicket() { return pricePerTicket; }
    public void setPricePerTicket(long pricePerTicket) { this.pricePerTicket = pricePerTicket; }
    public long getSubtotal() { return subtotal; }
    public void setSubtotal(long subtotal) { this.subtotal = subtotal; }
    public long getServiceFee() { return serviceFee; }
    public void setServiceFee(long serviceFee) { this.serviceFee = serviceFee; }
    public long getTotalAmount() { return totalAmount; }
    public void setTotalAmount(long totalAmount) { this.totalAmount = totalAmount; }
    public BookingStatus getStatus() { return status; }
    public void setStatus(BookingStatus status) { this.status = status; }
    public String getPaymentMethod() { return paymentMethod; }
    public void setPaymentMethod(String paymentMethod) { this.paymentMethod = paymentMethod; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public LocalDateTime getExpiresAt() { return expiresAt; }
    public void setExpiresAt(LocalDateTime expiresAt) { this.expiresAt = expiresAt; }
    public LocalDateTime getPaidAt() { return paidAt; }
    public void setPaidAt(LocalDateTime paidAt) { this.paidAt = paidAt; }
}
