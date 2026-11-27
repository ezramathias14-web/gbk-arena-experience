package com.gbkarena.service;

import com.gbkarena.dto.CheckoutForm;
import com.gbkarena.dto.PriceQuote;
import com.gbkarena.model.*;
import com.gbkarena.repository.BookingRepository;
import com.gbkarena.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Alur transaksi simulasi:
 * 1. reserve()  - kursi ditahan (HELD), booking PENDING dengan batas waktu.
 * 2. confirm()  - pembayaran simulasi, booking PAID, kursi BOOKED, tiket + QR dibuat.
 * 3. cancel() / expire - kursi dikembalikan menjadi AVAILABLE.
 * Tidak ada pembayaran uang sungguhan.
 */
@Service
public class BookingService {

    private static final Logger log = LoggerFactory.getLogger(BookingService.class);

    private final BookingRepository bookingRepository;
    private final UserRepository userRepository;
    private final PricingService pricingService;
    private final TicketService ticketService;
    private final EventService eventService;
    private final CodeGenerator codes;
    private final int holdMinutes;

    public BookingService(BookingRepository bookingRepository, UserRepository userRepository,
                          PricingService pricingService, TicketService ticketService, EventService eventService,
                          CodeGenerator codes, @Value("${gbk.booking.hold-minutes:10}") int holdMinutes) {
        this.bookingRepository = bookingRepository;
        this.userRepository = userRepository;
        this.pricingService = pricingService;
        this.ticketService = ticketService;
        this.eventService = eventService;
        this.codes = codes;
        this.holdMinutes = holdMinutes;
    }

    @Transactional
    public Booking reserve(Long eventId, List<Long> seatIds) {
        Event event = eventService.getById(eventId);
        List<Seat> seats = pricingService.loadAndValidate(eventId, seatIds, true);
        StadiumSection section = seats.get(0).getSection();
        PriceQuote quote = pricingService.build(section, seats);

        // Status diubah lewat entity -> @Version memastikan tidak ada double booking.
        seats.forEach(s -> s.setStatus(SeatStatus.HELD));

        Booking booking = new Booking(newBookingCode(), event, section, seats);
        booking.setPricePerTicket(quote.pricePerTicket());
        booking.setSubtotal(quote.subtotal());
        booking.setServiceFee(quote.serviceFee());
        booking.setTotalAmount(quote.total());
        booking.setExpiresAt(LocalDateTime.now().plusMinutes(holdMinutes));
        try {
            return bookingRepository.saveAndFlush(booking);
        } catch (ObjectOptimisticLockingFailureException e) {
            throw new BookingException("Kursi baru saja dipesan pengguna lain. Silakan pilih kursi lain.");
        }
    }

    @Transactional(readOnly = true)
    public Booking get(String bookingCode) {
        Booking b = bookingRepository.findByBookingCode(bookingCode)
                .orElseThrow(() -> new NotFoundException("Booking " + bookingCode + " tidak ditemukan."));
        // inisialisasi relasi lazy untuk view
        b.getSeats().size();
        b.getTickets().forEach(t -> t.getSeat().getLabel());
        b.getEvent().getTitle();
        b.getSection().getName();
        if (b.getUser() != null) b.getUser().getFullName();
        return b;
    }

    @Transactional
    public Booking confirm(String bookingCode, CheckoutForm form) {
        Booking booking = bookingRepository.findByBookingCode(bookingCode)
                .orElseThrow(() -> new NotFoundException("Booking " + bookingCode + " tidak ditemukan."));
        if (booking.isPaid()) return booking; // idempoten: klik dua kali tidak membuat tiket ganda
        if (!booking.isPending()) {
            throw new BookingException("Booking ini sudah " + booking.getStatus().name().toLowerCase()
                    + ". Silakan pilih kursi kembali.");
        }
        if (booking.getExpiresAt() != null && booking.getExpiresAt().isBefore(LocalDateTime.now())) {
            release(booking, BookingStatus.EXPIRED);
            throw new BookingException("Waktu pembayaran habis. Kursi telah dilepas, silakan pilih ulang.");
        }

        User user = userRepository.findByEmailIgnoreCase(form.getEmail().trim())
                .orElseGet(() -> userRepository.save(new User(form.getFullName().trim(), form.getEmail().trim().toLowerCase(), form.getPhone())));
        user.setFullName(form.getFullName().trim());
        if (form.getPhone() != null && !form.getPhone().isBlank()) user.setPhone(form.getPhone().trim());

        booking.setUser(user);
        booking.setPaymentMethod(form.getPaymentMethod());
        booking.setStatus(BookingStatus.PAID);
        booking.setPaidAt(LocalDateTime.now());
        booking.getSeats().forEach(s -> s.setStatus(SeatStatus.BOOKED));
        ticketService.issueTickets(booking);
        log.info("Booking {} PAID ({} tiket, total {})", booking.getBookingCode(), booking.getQuantity(), booking.getTotalAmount());
        return booking;
    }

    @Transactional
    public void cancel(String bookingCode) {
        bookingRepository.findByBookingCode(bookingCode)
                .filter(Booking::isPending)
                .ifPresent(b -> release(b, BookingStatus.CANCELLED));
    }

    @Transactional(readOnly = true)
    public List<Booking> findPaidByEmail(String email) {
        List<Booking> list = bookingRepository.findPaidByEmail(email.trim());
        list.forEach(b -> { b.getSeats().size(); b.getEvent().getTitle(); b.getSection().getName(); });
        return list;
    }

    /** Setiap menit: lepaskan kursi dari booking PENDING yang kedaluwarsa. */
    @Scheduled(fixedDelayString = "${gbk.booking.expiry-check-ms:60000}")
    @Transactional
    public void expireStaleBookings() {
        List<Booking> stale = bookingRepository.findByStatusAndExpiresAtBefore(BookingStatus.PENDING, LocalDateTime.now());
        stale.forEach(b -> release(b, BookingStatus.EXPIRED));
        if (!stale.isEmpty()) log.info("{} booking kedaluwarsa dilepas", stale.size());
    }

    private void release(Booking booking, BookingStatus newStatus) {
        booking.getSeats().forEach(s -> {
            if (s.getStatus() == SeatStatus.HELD) s.setStatus(SeatStatus.AVAILABLE);
        });
        booking.setStatus(newStatus);
    }

    private String newBookingCode() {
        String code;
        do {
            code = "BK" + codes.random(8);
        } while (bookingRepository.existsByBookingCode(code));
        return code;
    }
}
