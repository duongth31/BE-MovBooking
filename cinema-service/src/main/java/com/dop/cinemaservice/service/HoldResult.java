package com.dop.cinemaservice.service;

import java.math.BigDecimal;
import java.time.Instant;

public record HoldResult(Instant heldUntil, BigDecimal totalPrice) {
}