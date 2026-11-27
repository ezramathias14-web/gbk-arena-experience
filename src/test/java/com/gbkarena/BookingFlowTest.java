package com.gbkarena;

import com.gbkarena.dto.CheckoutForm;
import com.gbkarena.dto.PriceQuote;
import com.gbkarena.dto.SeatDto;
import com.gbkarena.model.*;
import com.gbkarena.repository.SeatRepository;
import com.gbkarena.service.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** Integration test: alur reserve -> confirm -> tiket, dengan database H2 + data dummy. */
@SpringBootTest
@ActiveProfiles("test")
class BookingFlowTest {

    @Autowired EventService eventService;
    @Autowired SeatService seatService;
    @Autowired PricingService pricingService;
    @Autowired BookingService bookingService;
    @Autowired TicketService ticketService;
    @Autowired QrCodeService qrCodeService;
    @Autowired SeatRepository seatRepository;
    @Autowired TicketPdfService ticketPdfService;

    private List<Long> availableSeats(Long eventId, String section, int n) {
        return seatService.seatMap(eventId, section).blocks().stream()
                .flatMap(b -> b.rows().stream()).flatMap(r -> r.seats().stream())
                .filter(s -> s.status().equals("AVAILABLE")).limit(n).map(SeatDto::id).toList();
    }

    private CheckoutForm form() {
        CheckoutForm f = new CheckoutForm();
        f.setFullName("Budi Tester");
        f.setEmail("budi@test.local");
        f.setPaymentMethod("E_WALLET");
        f.setAgree(true);
        return f;
    }

    @Test
    void seedDataLoaded() {
        assertTrue(eventService.findAll().size() >= 4);
        assertEquals(6, seatService.sections().size());
        assertTrue(eventService.findByType(EventType.FOOTBALL).size() >= 2);
        assertTrue(eventService.findByType(EventType.CONCERT).size() >= 2);
    }

    @Test
    void quoteIsCalculatedByBackend() {
        Event e = eventService.getBySlug("jakarta-thunder-vs-surabaya-sharks");
        PriceQuote q = pricingService.quote(e.getId(), availableSeats(e.getId(), "VVIP", 2));
        assertEquals(2, q.quantity());
        assertEquals(5_000_000L, q.subtotal());
        assertEquals(250_000L, q.serviceFee());
        assertEquals(5_250_000L, q.total());
    }

    @Test
    void fullBookingFlowIssuesTicketsWithQr() {
        Event e = eventService.getBySlug("aurora-skies-nusantara-night");
        List<Long> ids = availableSeats(e.getId(), "EAST", 3);

        Booking b = bookingService.reserve(e.getId(), ids);
        assertEquals(BookingStatus.PENDING, b.getStatus());
        assertEquals(3 * 500_000L + 75_000L, b.getTotalAmount());
        seatRepository.findAllById(ids).forEach(s -> assertEquals(SeatStatus.HELD, s.getStatus()));

        // kursi yang ditahan tidak bisa dipesan lagi
        assertThrows(BookingException.class, () -> bookingService.reserve(e.getId(), ids));

        bookingService.confirm(b.getBookingCode(), form());
        Booking paid = bookingService.get(b.getBookingCode());
        assertEquals(BookingStatus.PAID, paid.getStatus());
        assertEquals(3, paid.getTickets().size());
        seatRepository.findAllById(ids).forEach(s -> assertEquals(SeatStatus.BOOKED, s.getStatus()));

        Ticket t = paid.getTickets().get(0);
        assertTrue(t.getTicketNumber().startsWith("GBK-"));
        assertTrue(ticketService.verify(t.getTicketNumber()).valid());
        byte[] png = qrCodeService.png(t.getQrPayload(), 200);
        assertEquals((byte) 0x89, png[0]); // signature PNG

        // PDF e-ticket: satu halaman per tiket, diawali signature %PDF
        byte[] pdf = ticketPdfService.render(bookingService.get(b.getBookingCode()));
        assertEquals("%PDF", new String(pdf, 0, 4));
        assertTrue(pdf.length > 5_000);

        // konfirmasi ulang idempoten
        bookingService.confirm(b.getBookingCode(), form());
        assertEquals(3, bookingService.get(b.getBookingCode()).getTickets().size());
        assertFalse(bookingService.findPaidByEmail("BUDI@test.local").isEmpty());
    }

    @Test
    void cancelReleasesSeats() {
        Event e = eventService.getBySlug("bandung-lions-vs-medan-eagles");
        List<Long> ids = availableSeats(e.getId(), "NORTH", 2);
        Booking b = bookingService.reserve(e.getId(), ids);
        bookingService.cancel(b.getBookingCode());
        seatRepository.findAllById(ids).forEach(s -> assertEquals(SeatStatus.AVAILABLE, s.getStatus()));
        assertEquals(BookingStatus.CANCELLED, bookingService.get(b.getBookingCode()).getStatus());
    }

    @Test
    void cannotMixSections() {
        Event e = eventService.getBySlug("garuda-xi-vs-pacific-mariners");
        List<Long> mixed = new java.util.ArrayList<>(availableSeats(e.getId(), "VIP", 1));
        mixed.addAll(availableSeats(e.getId(), "SOUTH", 1));
        assertThrows(BookingException.class, () -> pricingService.quote(e.getId(), mixed));
    }
}
