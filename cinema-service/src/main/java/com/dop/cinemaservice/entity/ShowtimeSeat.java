package com.dop.cinemaservice.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.Instant;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * State of one seat for one showtime. A row is created as AVAILABLE for every
 * seat when the showtime is created.
 *
 * There are intentionally no setters: status changes must go through the
 * conditional UPDATE queries in the repository, never a read-then-write in Java.
 */
@Entity
@Table(
        name = "showtime_seat",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_showtime_seat_showtime_seat",
                columnNames = {"showtime_id", "seat_id"}),
        indexes = @Index(
                name = "idx_showtime_seat_status_held_until",
                columnList = "status, held_until"))
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ShowtimeSeat {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "showtime_id", nullable = false)
    private Showtime showtime;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "seat_id", nullable = false)
    private Seat seat;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private SeatStatus status;

    /** Booking that currently holds or owns this seat. Lives in booking-service: no foreign key. */
    @Column(name = "booking_id")
    private UUID bookingId;

    @Column(name = "held_until")
    private Instant heldUntil;

    public ShowtimeSeat(Showtime showtime, Seat seat) {
        this.showtime = showtime;
        this.seat = seat;
        this.status = SeatStatus.AVAILABLE;
    }
}
