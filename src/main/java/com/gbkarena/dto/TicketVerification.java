package com.gbkarena.dto;

public record TicketVerification(boolean valid, String ticketNumber, String event, String eventDate,
                                 String section, String seat, String status, String holder) { }
