package com.dop.cinemaservice.dto;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.math.BigDecimal;
import java.time.LocalDateTime;

public record CreateShowtimeRequest (
    @NotNull @Positive Long movieId,
    @NotNull @Positive Long roomId,
    @NotNull @Future LocalDateTime startTime,
    @NotNull @Positive @Digits(integer = 10, fraction = 2) BigDecimal price) {
    
}
