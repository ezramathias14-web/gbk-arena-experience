package com.gbkarena.controller;

import com.gbkarena.dto.RegisterForm;
import com.gbkarena.service.AccountService;
import com.gbkarena.service.BookingException;
import com.gbkarena.service.BookingService;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;

@Controller
public class AuthController {

    private final AccountService accountService;
    private final BookingService bookingService;

    public AuthController(AccountService accountService, BookingService bookingService) {
        this.accountService = accountService;
        this.bookingService = bookingService;
    }

    @GetMapping("/login")
    public String login(@AuthenticationPrincipal UserDetails me, Model model) {
        if (me != null) return "redirect:/account";
        model.addAttribute("page", "account");
        return "login";
    }

    @GetMapping("/register")
    public String registerForm(@AuthenticationPrincipal UserDetails me, Model model) {
        if (me != null) return "redirect:/account";
        model.addAttribute("form", new RegisterForm());
        model.addAttribute("page", "account");
        return "register";
    }

    @PostMapping("/register")
    public String register(@Valid @ModelAttribute("form") RegisterForm form, BindingResult binding,
                           HttpServletRequest request, Model model) {
        model.addAttribute("page", "account");
        if (binding.hasErrors()) return "register";
        try {
            accountService.register(form);
            request.login(form.getEmail().trim().toLowerCase(), form.getPassword()); // langsung masuk
            return "redirect:/account?welcome";
        } catch (BookingException e) {
            model.addAttribute("error", e.getMessage());
            return "register";
        } catch (ServletException e) {
            return "redirect:/login?registered";
        }
    }

    @GetMapping("/account")
    public String account(@AuthenticationPrincipal UserDetails me, Model model) {
        model.addAttribute("user", accountService.findByEmail(me.getUsername()).orElseThrow());
        model.addAttribute("bookings", bookingService.findPaidByEmail(me.getUsername()));
        model.addAttribute("page", "account");
        return "account";
    }
}
