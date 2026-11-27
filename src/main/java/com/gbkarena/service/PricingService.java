package com.gbkarena.service;

import com.gbkarena.dto.PriceQuote;
import com.gbkarena.dto.SeatDto;
import com.gbkarena.model.Seat;
import com.gbkarena.model.SeatStatus;
import com.gbkarena.model.StadiumSection;
import com.gbkarena.repository.SeatRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;

/**
 * Semua perhitungan harga dilakukan di sini (backend Java), bukan di browser.
 */
@Service
public class PricingService {

    /** Harga simulasi resmi per kategori (Rupiah). Dipakai juga oleh DataSeeder. */
    public static final Map<String, Long> PRICE_LIST = Map.of(
            "VVIP", 2_500_000L,
            "VIP", 1_500_000L,
            "WEST", 750_000L,
            "EAST", 500_000L,
            "NORTH", 350_000L,
            "SOUTH", 350_000L);

    /** Biaya layanan 5% dari subtotal. */
    public static final int SERVICE_FEE_PERCENT = 5;

    /** Maksimal tiket per transaksi. */
    public static final int MAX_TICKETS = 8;

    private final SeatRepository seatRepository;
    private final FormatService fmt;

    public PricingService(SeatRepository seatRepository, FormatService fmt) {
        this.seatRepository = seatRepository;
        this.fmt = fmt;
    }

    /** Biaya layanan, dibulatkan ke atas ke Rp1 terdekat (aritmetika integer). */
    public long serviceFee(long subtotal) {
        return (subtotal * SERVICE_FEE_PERCENT + 99) / 100;
    }

    /** Menghitung harga murni (tanpa database) - mudah diuji unit. */
    public long[] calculate(long pricePerTicket, int quantity) {
        if (quantity <= 0) throw new BookingException("Pilih minimal 1 kursi.");
        if (quantity > MAX_TICKETS) throw new BookingException("Maksimal " + MAX_TICKETS + " tiket per transaksi.");
        long subtotal = pricePerTicket * quantity;
        long fee = serviceFee(subtotal);
        return new long[]{subtotal, fee, subtotal + fee};
    }

    /**
     * Validasi kursi lalu hitung harga. Semua kursi harus berasal dari event & kategori yang sama dan masih tersedia.
     */
    @Transactional(readOnly = true)
    public PriceQuote quote(Long eventId, Collection<Long> seatIds) {
        List<Seat> seats = loadAndValidate(eventId, seatIds, true);
        StadiumSection section = seats.get(0).getSection();
        return build(section, seats);
    }

    public PriceQuote build(StadiumSection section, List<Seat> seats) {
        long[] r = calculate(section.getPrice(), seats.size());
        return new PriceQuote(section.getCode(), section.getName(), seats.size(),
                section.getPrice(), r[0], r[1], r[2],
                fmt.rupiah(section.getPrice()), fmt.rupiah(r[0]), fmt.rupiah(r[1]), fmt.rupiah(r[2]),
                seats.stream().map(SeatDto::of).toList());
    }

    /** Dipakai PricingService & BookingService. */
    List<Seat> loadAndValidate(Long eventId, Collection<Long> seatIds, boolean requireAvailable) {
        if (seatIds == null || seatIds.isEmpty()) throw new BookingException("Pilih minimal 1 kursi.");
        LinkedHashSet<Long> unique = new LinkedHashSet<>(seatIds);
        if (unique.size() > MAX_TICKETS) {
            throw new BookingException("Maksimal " + MAX_TICKETS + " tiket per transaksi.");
        }
        List<Seat> seats = seatRepository.findAllWithSectionByIdIn(unique);
        if (seats.size() != unique.size()) throw new BookingException("Sebagian kursi tidak ditemukan.");

        String sectionCode = seats.get(0).getSection().getCode();
        for (Seat s : seats) {
            if (!s.getEvent().getId().equals(eventId)) {
                throw new BookingException("Kursi " + s.getLabel() + " bukan milik event ini.");
            }
            if (!s.getSection().getCode().equals(sectionCode)) {
                throw new BookingException("Semua kursi dalam satu transaksi harus di kategori tribun yang sama.");
            }
            if (requireAvailable && s.getStatus() != SeatStatus.AVAILABLE) {
                throw new BookingException("Kursi " + s.getLabel() + " sudah tidak tersedia. Silakan pilih kursi lain.");
            }
        }
        seats.sort((a, b) -> a.getLabel().compareTo(b.getLabel()));
        return seats;
    }
}
