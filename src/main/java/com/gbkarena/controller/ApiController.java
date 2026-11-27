package com.gbkarena.controller;

import com.gbkarena.dto.*;
import com.gbkarena.service.PricingService;
import com.gbkarena.service.SeatService;
import com.gbkarena.service.StadiumZoneService;
import com.gbkarena.service.TicketService;
import com.gbkarena.service.VenueService;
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
    private final VenueService venueService;
    private final StadiumZoneService zoneService;

    public ApiController(SeatService seatService, PricingService pricingService, TicketService ticketService,
                         VenueService venueService, StadiumZoneService zoneService) {
        this.zoneService = zoneService;
        this.seatService = seatService;
        this.pricingService = pricingService;
        this.ticketService = ticketService;
        this.venueService = venueService;
    }

    /**
     * Identifikasi tribun dari titik yang diklik di model 3D (koordinat meter).
     * Contoh: /api/stadium/zone?x=0&y=20&z=-110 -> NORTH (belakang gawang utara).
     */
    @GetMapping("/stadium/zone")
    public SectionDto zone(@RequestParam double x, @RequestParam double y, @RequestParam double z,
                           @RequestParam(required = false) Long eventId) {
        String code = zoneService.classify(x, y, z);
        return seatService.sectionSummaries(eventId).stream()
                .filter(s -> s.code().equals(code)).findFirst()
                .orElseThrow(() -> new com.gbkarena.service.NotFoundException("Tribun " + code + " tidak ditemukan."));
    }

    /** Lokasi GBK + tautan Google Maps + titik akses transportasi. */
    @GetMapping("/venue")
    public VenueInfo venue() {
        return venueService.info();
    }

    /** Pencari rute & info sekitar GBK, contoh: /api/venue/search?q=MRT terdekat */
    @GetMapping("/venue/search")
    public VenueInfo.SearchResult venueSearch(@RequestParam(defaultValue = "") String q) {
        return venueService.search(q, 6);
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
