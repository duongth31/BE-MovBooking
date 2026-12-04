package com.dop.bookingservice.entity;

import com.dop.bookingservice.exception.InvalidBookingStateException;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;


@Entity
@Table(
        name = "booking",
        indexes = {
                @Index(name = "idx_booking_status_updated_at", columnList = "status, updated_at"),
                @Index(name = "idx_booking_status_held_until", columnList = "status, held_until"),
                @Index(name = "idx_booking_user_id", columnList = "user_id")})
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Booking {

    @Id
    private UUID id;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(name = "showtime_id", nullable = false)
    private Long showtimeId;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "booking_seat", joinColumns = @JoinColumn(name = "booking_id"))
    @Column(name = "seat_id", nullable = false)
    private Set<Long> seatIds = new HashSet<>();

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 30)
    private BookingStatus status;

    @Column(name = "total_price", precision = 12, scale = 2)
    private BigDecimal totalPrice;

    @Column(name = "held_until")
    private Instant heldUntil;

    @Column(name = "failure_reason", length = 500)
    private String failureReason;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

 
    @Version
    private Long version;

    public static Booking pending(UUID userId, Long showtimeId, Collection<Long> seatIds, Instant now) {
        Booking booking = new Booking();
        booking.id = UUID.randomUUID();
        booking.userId = userId;
        booking.showtimeId = showtimeId;
        booking.seatIds.addAll(seatIds);
        booking.status = BookingStatus.PENDING;
        booking.createdAt = now;
        booking.updatedAt = now;
        return booking;
    }

    public Set<Long> getSeatIds() {
        return Collections.unmodifiableSet(seatIds);
    }

    public boolean holdExpired(Instant now) {
        return heldUntil != null && heldUntil.isBefore(now);
    }

    public void seatsHeld(Instant heldUntil, BigDecimal totalPrice, Instant now) {
        move(BookingStatus.PENDING, BookingStatus.AWAITING_PAYMENT, now);
        this.heldUntil = heldUntil;
        this.totalPrice = totalPrice;
    }

    public void failed(String reason, Instant now) {
        move(BookingStatus.PENDING, BookingStatus.FAILED, now);
        this.failureReason = reason;
    }

    public void paid(Instant now) {
        move(BookingStatus.AWAITING_PAYMENT, BookingStatus.PAID, now);
    }

    public void cancelled(String reason, Instant now) {
        move(BookingStatus.AWAITING_PAYMENT, BookingStatus.CANCELLED, now);
        this.failureReason = reason;
    }

    public void confirmed(Instant now) {
        move(BookingStatus.PAID, BookingStatus.CONFIRMED, now);
    }

    public void refundRequired(String reason, Instant now) {
        move(BookingStatus.PAID, BookingStatus.REFUND_REQUIRED, now);
        this.failureReason = reason;
    }

    private void move(BookingStatus from, BookingStatus to, Instant now) {
        if (status != from) {
            throw new InvalidBookingStateException(
                    "Booking " + id + " is " + status + ", it cannot become " + to);
        }
        status = to;
        updatedAt = now;
    }
}
