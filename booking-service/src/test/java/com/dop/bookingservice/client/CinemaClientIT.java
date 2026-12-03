package com.dop.bookingservice.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.dop.bookingservice.exception.CinemaRejectedRequestException;
import com.dop.bookingservice.exception.SeatsUnavailableException;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

/**
 * Integration test against a RUNNING cinema-service (localhost:9091, dev seed data).
 * The *IT name keeps it out of the normal build: run it on demand with
 *   mvnw -pl booking-service test -Dtest=CinemaClientIT
 * Uses seat 10 (A10) of showtime 1.
 */
@SpringBootTest
class CinemaClientIT {

    private static final long SHOWTIME_ID = 1L;
    private static final long SEAT_ID = 10L;

    @Autowired
    private CinemaClient cinemaClient;

    private final UUID bookingA = UUID.randomUUID();
    private final UUID bookingB = UUID.randomUUID();

    @AfterEach
    void cleanUp() {
        cinemaClient.release(bookingA);
        cinemaClient.release(bookingB);
    }

    @Test
    void holdThenSecondBookingIsRefusedThenReleaseIsIdempotent() {
        HeldSeats held = cinemaClient.hold(SHOWTIME_ID, List.of(SEAT_ID), bookingA);
        assertTrue(held.heldUntil().isAfter(Instant.now()), "hold must expire in the future");
        assertEquals(0, held.totalPrice().compareTo(new BigDecimal("90000")), "price comes from cinema");

        assertThrows(SeatsUnavailableException.class,
                () -> cinemaClient.hold(SHOWTIME_ID, List.of(SEAT_ID), bookingB));

        assertEquals(1, cinemaClient.release(bookingA));
        assertEquals(0, cinemaClient.release(bookingA));
    }

    @Test
    void unknownSeatIsARejectedRequest() {
        assertThrows(CinemaRejectedRequestException.class,
                () -> cinemaClient.hold(SHOWTIME_ID, List.of(999_999L), bookingA));
    }
}
