package com.dop.bookingservice.client;

import java.math.BigDecimal;
import java.time.Instant;


public record HeldSeats(Instant heldUntil, BigDecimal totalPrice) {
}
