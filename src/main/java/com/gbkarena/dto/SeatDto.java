package com.gbkarena.dto;

import com.gbkarena.model.Seat;

public record SeatDto(Long id, String block, String row, int number, String status, String label, boolean premium) {

    public static SeatDto of(Seat s) {
        return new SeatDto(s.getId(), s.getBlockCode(), s.getRowLabel(), s.getSeatNumber(), s.getStatus().name(),
                s.getLabel(), s.getSection().isPremium());
    }
}
