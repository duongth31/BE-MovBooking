package com.dop.bookingservice.mapper;

import com.dop.bookingservice.dto.BookingResponse;
import com.dop.bookingservice.entity.Booking;

public final class BookingMapper {

    private BookingMapper() {}

    public static BookingResponse toResponse(Booking booking) {
        return new BookingResponse(
                booking.getId(),
                booking.getShowtimeId(),
                booking.getSeatIds().stream().sorted().toList(),
                booking.getStatus(),
                booking.getTotalPrice(),
                booking.getHeldUntil(),
                booking.getFailureReason(),
                booking.getCreatedAt());
    }
}
