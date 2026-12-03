package com.dop.cinemaservice.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import java.time.Duration;
import jakarta.validation.constraints.NotNull;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties(prefix = "cinema")
public record  CinemaProperties (
    @NotNull Duration cleaningBuffer,
    @NotNull Duration seatHoldDuration) {
    
}
