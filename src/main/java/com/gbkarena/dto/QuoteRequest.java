package com.gbkarena.dto;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.util.List;

public record QuoteRequest(@NotNull Long eventId, @NotEmpty List<Long> seatIds) { }
