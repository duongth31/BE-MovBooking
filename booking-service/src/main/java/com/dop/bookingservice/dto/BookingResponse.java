package com.dop.bookingservice.dto;

import com.dop.bookingservice.entity.BookingStatus;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record BookingResponse(
        UUID id,
        Long showtimeId,
        List<Long> seatIds,
        BookingStatus status,
        BigDecimal totalPrice,
        Instant heldUntil,
        String failureReason,
        Instant createdAt) {
}
