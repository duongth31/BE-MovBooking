package com.dop.bookingservice.config;

import jakarta.validation.constraints.NotNull;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;


@Validated
@ConfigurationProperties(prefix = "booking.recovery")
public record RecoveryProperties(@NotNull Duration stuckAfter) {
}
