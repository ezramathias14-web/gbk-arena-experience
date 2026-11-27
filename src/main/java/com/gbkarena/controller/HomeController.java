package com.gbkarena.controller;

import com.gbkarena.model.EventType;
import com.gbkarena.service.EventService;
import com.gbkarena.service.SeatService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class HomeController {

    private final EventService eventService;
    private final SeatService seatService;

    public HomeController(EventService eventService, SeatService seatService) {
        this.eventService = eventService;
        this.seatService = seatService;
    }

    @GetMapping("/")
    public String home(Model model) {
        model.addAttribute("featured", eventService.featured());
        model.addAttribute("footballEvents", eventService.findByType(EventType.FOOTBALL));
        model.addAttribute("concertEvents", eventService.findByType(EventType.CONCERT));
        model.addAttribute("sections", seatService.sectionSummaries(null));
        model.addAttribute("events", eventService.findAll());
        model.addAttribute("minPrice", seatService.sectionSummaries(null).stream()
                .min(java.util.Comparator.comparingLong(com.gbkarena.dto.SectionDto::price))
                .map(com.gbkarena.dto.SectionDto::priceLabel).orElse("-"));
        model.addAttribute("page", "home");
        return "index";
    }

    /** Explore Stadium: tampilan 3D bebas tanpa memilih event. */
    @GetMapping("/stadium")
    public String stadium(Model model) {
        model.addAttribute("sections", seatService.sectionSummaries(null));
        model.addAttribute("events", eventService.findAll());
        model.addAttribute("page", "stadium");
        return "stadium";
    }

    @GetMapping("/about")
    public String about(Model model) {
        model.addAttribute("page", "about");
        return "about";
    }
}
