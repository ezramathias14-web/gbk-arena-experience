package com.gbkarena.dto;

import java.util.List;

/** Hasil perhitungan harga oleh backend Java. */
public record PriceQuote(String sectionCode, String sectionName, int quantity,
                         long pricePerTicket, long subtotal, long serviceFee, long total,
                         String pricePerTicketLabel, String subtotalLabel, String serviceFeeLabel, String totalLabel,
                         List<SeatDto> seats) { }
