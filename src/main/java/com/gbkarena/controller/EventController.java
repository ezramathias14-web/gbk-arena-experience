package com.gbkarena.controller;

import com.gbkarena.model.Event;
import com.gbkarena.model.EventType;
import com.gbkarena.service.EventService;
import com.gbkarena.service.PricingService;
import com.gbkarena.service.SeatService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
@RequestMapping("/events")
public class EventController {

    private final EventService eventService;
    private final SeatService seatService;

    public EventController(EventService eventService, SeatService seatService) {
        this.eventService = eventService;
        this.seatService = seatService;
    }

    @GetMapping
    public String list(@RequestParam(required = false) String type, Model model) {
        EventType t = EventService.parseType(type);
        model.addAttribute("events", eventService.findByType(t));
        model.addAttribute("activeType", t == null ? "all" : t.name().toLowerCase());
        model.addAttribute("page", "events");
        return "events";
    }

    @GetMapping("/{slug}")
    public String detail(@PathVariable String slug, Model model) {
        Event event = eventService.getBySlug(slug);
        model.addAttribute("event", event);
        model.addAttribute("sections", seatService.sectionSummaries(event.getId()));
        model.addAttribute("totalAvailable", seatService.totalAvailable(event.getId()));
        model.addAttribute("page", "events");
        return "event-detail";
    }

    /** Halaman utama pemesanan: stadion 3D + denah 2D + seat map. */
    @GetMapping("/{slug}/book")
    public String book(@PathVariable String slug, @RequestParam(required = false) String section, Model model) {
        Event event = eventService.getBySlug(slug);
        model.addAttribute("event", event);
        model.addAttribute("sections", seatService.sectionSummaries(event.getId()));
        model.addAttribute("initialSection", section == null ? "" : section.toUpperCase());
        model.addAttribute("maxTickets", PricingService.MAX_TICKETS);
        model.addAttribute("serviceFeePercent", PricingService.SERVICE_FEE_PERCENT);
        model.addAttribute("page", "events");
        return "booking";
    }
}
