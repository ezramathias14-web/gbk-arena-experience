package com.gbkarena.controller;

import com.gbkarena.dto.*;
import com.gbkarena.service.PricingService;
import com.gbkarena.service.SeatService;
import com.gbkarena.service.TicketService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/** REST API yang dipanggil JavaScript (Three.js & seat map). */
@RestController
@RequestMapping("/api")
public class ApiController {

    private final SeatService seatService;
    private final PricingService pricingService;
    private final TicketService ticketService;

    public ApiController(SeatService seatService, PricingService pricingService, TicketService ticketService) {
        this.seatService = seatService;
        this.pricingService = pricingService;
        this.ticketService = ticketService;
    }

    @GetMapping("/sections")
    public List<SectionDto> sections(@RequestParam(required = false) Long eventId) {
        return seatService.sectionSummaries(eventId);
    }

    @GetMapping("/events/{eventId}/availability")
    public Map<String, Long> availability(@PathVariable Long eventId) {
        return seatService.availableBySection(eventId);
    }

    @GetMapping("/events/{eventId}/sections/{code}/seats")
    public SectionSeatsDto seats(@PathVariable Long eventId, @PathVariable String code) {
        return seatService.seatMap(eventId, code);
    }

    /** Perhitungan harga oleh backend Java. */
    @PostMapping("/pricing/quote")
    public PriceQuote quote(@Valid @RequestBody QuoteRequest request) {
        return pricingService.quote(request.eventId(), request.seatIds());
    }

    @GetMapping("/tickets/{ticketNumber}/verify")
    public TicketVerification verify(@PathVariable String ticketNumber) {
        return ticketService.verify(ticketNumber);
    }
}
