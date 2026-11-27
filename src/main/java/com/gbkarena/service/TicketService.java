package com.gbkarena.service;

import com.gbkarena.dto.TicketVerification;
import com.gbkarena.model.Booking;
import com.gbkarena.model.Seat;
import com.gbkarena.model.Ticket;
import com.gbkarena.repository.TicketRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.format.DateTimeFormatter;
import java.util.HashSet;
import java.util.Set;

@Service
public class TicketService {

    private static final DateTimeFormatter YMD = DateTimeFormatter.ofPattern("yyMMdd");

    private final TicketRepository ticketRepository;
    private final CodeGenerator codes;
    private final FormatService fmt;

    public TicketService(TicketRepository ticketRepository, CodeGenerator codes, FormatService fmt) {
        this.ticketRepository = ticketRepository;
        this.codes = codes;
        this.fmt = fmt;
    }

    /** Membuat satu tiket per kursi untuk booking yang sudah dibayar. */
    @Transactional
    public void issueTickets(Booking booking) {
        Set<String> used = new HashSet<>();
        for (Seat seat : booking.getSeats()) {
            String number;
            do {
                number = "GBK-" + booking.getEvent().getEventDate().format(YMD) + "-" + codes.random(6);
            } while (!used.add(number) || ticketRepository.existsByTicketNumber(number));

            String payload = String.join("|",
                    "GBKARENA", number, booking.getBookingCode(),
                    "EVT" + booking.getEvent().getId(), booking.getSection().getCode(), seat.getLabel());
            booking.getTickets().add(new Ticket(number, booking, seat, payload));
        }
    }

    @Transactional(readOnly = true)
    public Ticket get(String ticketNumber) {
        return ticketRepository.findByTicketNumber(ticketNumber)
                .orElseThrow(() -> new NotFoundException("Tiket " + ticketNumber + " tidak ditemukan."));
    }

    @Transactional(readOnly = true)
    public TicketVerification verify(String ticketNumber) {
        return ticketRepository.findByTicketNumber(ticketNumber)
                .map(t -> new TicketVerification(true, t.getTicketNumber(), t.getBooking().getEvent().getTitle(),
                        fmt.dateTime(t.getBooking().getEvent().getEventDate()),
                        t.getSeat().getSection().getName(), t.getSeat().getLabel(), t.getStatus(),
                        t.getBooking().getUser() == null ? "-" : t.getBooking().getUser().getFullName()))
                .orElse(new TicketVerification(false, ticketNumber, null, null, null, null, "NOT_FOUND", null));
    }
}
