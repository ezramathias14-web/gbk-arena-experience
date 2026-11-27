package com.gbkarena.service;

/** Kesalahan bisnis (kursi tidak tersedia, booking kedaluwarsa, dll). Pesan aman ditampilkan ke pengguna. */
public class BookingException extends RuntimeException {
    public BookingException(String message) { super(message); }
}
