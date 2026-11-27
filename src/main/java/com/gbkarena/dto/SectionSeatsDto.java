package com.gbkarena.dto;

import java.util.List;

/** Struktur seat map: section -> blok -> baris -> kursi. */
public record SectionSeatsDto(SectionDto section, List<Block> blocks) {

    public record Block(String code, List<Row> rows) { }

    public record Row(String label, List<SeatDto> seats) { }
}
