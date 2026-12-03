package com.dop.cinemaservice.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record ShowtimeResponse(
        Long id,
        Long movieId,
        String movieTitle,
        Long cinemaId,
        String cinemaName,
        String roomName,
        LocalDateTime startTime,
        LocalDateTime endTime,
        BigDecimal price) {
}
