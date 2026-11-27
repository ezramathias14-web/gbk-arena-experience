package com.gbkarena.controller;

import com.gbkarena.service.BookingException;
import com.gbkarena.service.NotFoundException;
import org.springframework.http.HttpStatus;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;

/** Halaman error yang ramah untuk controller Thymeleaf. */
@ControllerAdvice(assignableTypes = {HomeController.class, EventController.class, CheckoutController.class, TicketController.class, AuthController.class})
public class WebExceptionHandler {

    @ExceptionHandler(NotFoundException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public String notFound(NotFoundException e, Model model) {
        model.addAttribute("title", "Tidak ditemukan");
        model.addAttribute("message", e.getMessage());
        return "error";
    }

    @ExceptionHandler(BookingException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public String business(BookingException e, Model model) {
        model.addAttribute("title", "Transaksi tidak dapat diproses");
        model.addAttribute("message", e.getMessage());
        return "error";
    }
}
