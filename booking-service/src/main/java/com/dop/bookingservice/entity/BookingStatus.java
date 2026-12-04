package com.dop.bookingservice.entity;

public enum BookingStatus {
    PENDING,
    AWAITING_PAYMENT,
    PAID,
    CONFIRMED,
    FAILED,
    CANCELLED,
    REFUND_REQUIRED
}
