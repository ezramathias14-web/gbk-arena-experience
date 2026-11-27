package com.gbkarena.controller;

import com.gbkarena.dto.CheckoutForm;
import com.gbkarena.model.Booking;
import com.gbkarena.service.BookingException;
import com.gbkarena.service.BookingService;
import com.gbkarena.service.EventService;
import com.gbkarena.service.PricingService;
import jakarta.validation.Valid;
import com.gbkarena.service.AccountService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.List;

@Controller
@RequestMapping("/checkout")
public class CheckoutController {

    private final BookingService bookingService;
    private final EventService eventService;
    private final AccountService accountService;

    public CheckoutController(BookingService bookingService, EventService eventService, AccountService accountService) {
        this.bookingService = bookingService;
        this.eventService = eventService;
        this.accountService = accountService;
    }

    /** Dari halaman seat map: menahan kursi lalu menuju halaman checkout. */
    @PostMapping
    public String start(@RequestParam Long eventId, @RequestParam(required = false) List<Long> seatIds,
                        RedirectAttributes ra) {
        try {
            Booking booking = bookingService.reserve(eventId, seatIds);
            return "redirect:/checkout/" + booking.getBookingCode();
        } catch (BookingException e) {
            ra.addFlashAttribute("error", e.getMessage());
            return "redirect:/events/" + eventService.getById(eventId).getSlug() + "/book";
        }
    }

    @GetMapping("/{code}")
    public String view(@PathVariable String code, @AuthenticationPrincipal UserDetails me, Model model) {
        Booking booking = bookingService.get(code);
        if (booking.isPaid()) return "redirect:/tickets/" + code;
        model.addAttribute("booking", booking);
        if (!model.containsAttribute("form")) {
            CheckoutForm form = new CheckoutForm();
            // pengguna yang sudah login: data pemesan terisi otomatis dari akun
            if (me != null) accountService.findByEmail(me.getUsername()).ifPresent(u -> {
                form.setFullName(u.getFullName());
                form.setEmail(u.getEmail());
                form.setPhone(u.getPhone());
            });
            model.addAttribute("form", form);
        }
        model.addAttribute("serviceFeePercent", PricingService.SERVICE_FEE_PERCENT);
        model.addAttribute("page", "events");
        return "checkout";
    }

    @PostMapping("/{code}/confirm")
    public String confirm(@PathVariable String code, @Valid @ModelAttribute("form") CheckoutForm form,
                          BindingResult binding, Model model, RedirectAttributes ra) {
        if (!form.isAgree()) {
            binding.rejectValue("agree", "agree", "Centang persetujuan bahwa ini adalah transaksi simulasi.");
        }
        if (binding.hasErrors()) {
            model.addAttribute("booking", bookingService.get(code));
            model.addAttribute("serviceFeePercent", PricingService.SERVICE_FEE_PERCENT);
            model.addAttribute("page", "events");
            return "checkout";
        }
        try {
            bookingService.confirm(code, form);
            ra.addFlashAttribute("success", "Pembayaran simulasi berhasil! E-ticket Anda sudah terbit.");
            return "redirect:/tickets/" + code;
        } catch (BookingException e) {
            Booking booking = bookingService.get(code);
            ra.addFlashAttribute("error", e.getMessage());
            return "redirect:/events/" + booking.getEvent().getSlug() + "/book";
        }
    }

    @PostMapping("/{code}/cancel")
    public String cancel(@PathVariable String code, RedirectAttributes ra) {
        Booking booking = bookingService.get(code);
        bookingService.cancel(code);
        ra.addFlashAttribute("info", "Pemesanan dibatalkan. Kursi telah dilepas.");
        return "redirect:/events/" + booking.getEvent().getSlug() + "/book";
    }
}
