package com.gbkarena.controller;

import com.gbkarena.model.Booking;
import com.gbkarena.model.Ticket;
import com.gbkarena.service.BookingService;
import com.gbkarena.service.QrCodeService;
import com.gbkarena.service.TicketPdfService;
import com.gbkarena.service.TicketService;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.concurrent.TimeUnit;

@Controller
public class TicketController {

    private final BookingService bookingService;
    private final TicketService ticketService;
    private final QrCodeService qrCodeService;
    private final TicketPdfService ticketPdfService;

    public TicketController(BookingService bookingService, TicketService ticketService, QrCodeService qrCodeService,
                            TicketPdfService ticketPdfService) {
        this.bookingService = bookingService;
        this.ticketService = ticketService;
        this.qrCodeService = qrCodeService;
        this.ticketPdfService = ticketPdfService;
    }

    /** Unduh semua tiket dalam satu booking sebagai file PDF (dibuat oleh Java/OpenPDF). */
    @GetMapping(value = "/tickets/{code}/pdf", produces = MediaType.APPLICATION_PDF_VALUE)
    public ResponseEntity<byte[]> pdf(@PathVariable String code) {
        Booking booking = bookingService.get(code);
        byte[] pdf = ticketPdfService.render(booking);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename("E-Ticket-" + booking.getBookingCode() + ".pdf").build().toString())
                .contentType(MediaType.APPLICATION_PDF)
                .cacheControl(CacheControl.noStore())
                .body(pdf);
    }

    /** E-ticket untuk satu booking (satu kartu per kursi). */
    @GetMapping("/tickets/{code}")
    public String tickets(@PathVariable String code, Model model) {
        Booking booking = bookingService.get(code);
        if (!booking.isPaid()) return "redirect:/checkout/" + code;
        model.addAttribute("booking", booking);
        model.addAttribute("page", "tickets");
        return "ticket";
    }

    /** Gambar QR Code PNG yang dibuat oleh Java (ZXing). */
    @GetMapping(value = "/tickets/qr/{ticketNumber}.png", produces = MediaType.IMAGE_PNG_VALUE)
    public ResponseEntity<byte[]> qr(@PathVariable String ticketNumber) {
        Ticket ticket = ticketService.get(ticketNumber);
        return ResponseEntity.ok()
                .cacheControl(CacheControl.maxAge(1, TimeUnit.HOURS))
                .contentType(MediaType.IMAGE_PNG)
                .body(qrCodeService.png(ticket.getQrPayload(), 320));
    }

    /** Cari tiket berdasarkan email atau kode booking. */
    @GetMapping("/my-tickets")
    public String myTickets(@RequestParam(required = false) String q, Model model) {
        model.addAttribute("page", "tickets");
        model.addAttribute("q", q);
        if (q != null && !q.isBlank()) {
            String query = q.trim();
            if (query.toUpperCase().startsWith("BK") && !query.contains("@")) {
                return "redirect:/tickets/" + query.toUpperCase();
            }
            model.addAttribute("bookings", bookingService.findPaidByEmail(query));
        }
        return "my-tickets";
    }

    @GetMapping("/verify/{ticketNumber}")
    public String verify(@PathVariable String ticketNumber, Model model) {
        model.addAttribute("result", ticketService.verify(ticketNumber));
        model.addAttribute("page", "tickets");
        return "verify";
    }
}
