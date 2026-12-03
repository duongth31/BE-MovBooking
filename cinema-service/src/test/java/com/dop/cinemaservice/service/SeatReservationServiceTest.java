package com.dop.cinemaservice.service;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

import com.dop.cinemaservice.entity.SeatStatus;
import com.dop.cinemaservice.entity.Showtime;
import com.dop.cinemaservice.entity.ShowtimeSeat;
import com.dop.cinemaservice.exception.SeatUnavailableException;
import com.dop.cinemaservice.repository.ShowtimeRepository;
import com.dop.cinemaservice.repository.ShowtimeSeatRepository;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

/**
 * Runs against the dev database (seeded by DevDataSeeder). Every booking created
 * here is released in {@link #releaseHolds()}, so seats are free again for the next run.
 */
@SpringBootTest
class SeatReservationServiceTest {

    @Autowired
    private SeatReservationService service;

    @Autowired
    private ShowtimeRepository showtimeRepository;

    @Autowired
    private ShowtimeSeatRepository showtimeSeatRepository;

    private Long showtimeId;
    private final List<UUID> bookingsToRelease = new ArrayList<>();

    @BeforeEach
    void pickShowtime() {
        List<Showtime> showtimes = showtimeRepository.findAll();
        assertFalse(showtimes.isEmpty(), "No showtime in the database: run the app once so DevDataSeeder fills it");
        showtimeId = showtimes.get(0).getId();
    }

    @AfterEach
    void releaseHolds() {
        bookingsToRelease.forEach(service::release);
        bookingsToRelease.clear();
    }

    @RepeatedTest(10)
    void onlyOneBookingCanHoldTheSameSeat() throws InterruptedException {
        Long seat = availableSeats(1).get(0);
        UUID a = newBooking();
        UUID b = newBooking();

        List<Attempt> attempts = runAtTheSameTime(
                () -> service.hold(showtimeId, List.of(seat), a),
                () -> service.hold(showtimeId, List.of(seat), b));

        UUID winner = assertExactlyOneWinner(attempts, List.of(a, b));
        ShowtimeSeat state = seatState(seat);
        assertEquals(SeatStatus.HELD, state.getStatus());
        assertEquals(winner, state.getBookingId());
    }

    @RepeatedTest(10)
    void overlappingHoldsInOppositeOrderDoNotDeadlock() throws InterruptedException {
        List<Long> seats = availableSeats(2);
        Long first = seats.get(0);
        Long second = seats.get(1);
        UUID a = newBooking();
        UUID b = newBooking();

        // Same two seats, opposite order: without a fixed lock order this is the
        // classic deadlock. The loser must get SeatUnavailableException, never a
        // deadlock or lock-timeout error.
        List<Attempt> attempts = runAtTheSameTime(
                () -> service.hold(showtimeId, List.of(first, second), a),
                () -> service.hold(showtimeId, List.of(second, first), b));

        UUID winner = assertExactlyOneWinner(attempts, List.of(a, b));

        // All-or-nothing: the winner holds both seats, the loser holds none.
        for (Long seat : seats) {
            ShowtimeSeat state = seatState(seat);
            assertEquals(SeatStatus.HELD, state.getStatus());
            assertEquals(winner, state.getBookingId());
        }
    }

    @Test
    void holdingAgainWithTheSameBookingIsIdempotent() {
        Long seat = availableSeats(1).get(0);
        UUID booking = newBooking();

        service.hold(showtimeId, List.of(seat), booking);

        // booking-service retrying after a timeout must not be told the seat is gone.
        assertDoesNotThrow(() -> service.hold(showtimeId, List.of(seat), booking));
        assertEquals(booking, seatState(seat).getBookingId());
    }

    // ---- helpers ----

    private record Attempt(int index, Throwable error) {
        boolean succeeded() {
            return error == null;
        }
    }

    /** Starts every task on its own thread and releases them all at the same instant. */
    private List<Attempt> runAtTheSameTime(Callable<?>... tasks) throws InterruptedException {
        ExecutorService pool = Executors.newFixedThreadPool(tasks.length);
        CountDownLatch ready = new CountDownLatch(tasks.length);
        CountDownLatch go = new CountDownLatch(1);
        try {
            List<Future<?>> futures = new ArrayList<>();
            for (Callable<?> task : tasks) {
                futures.add(pool.submit(() -> {
                    ready.countDown();
                    go.await();
                    return task.call();
                }));
            }
            assertTrue(ready.await(5, TimeUnit.SECONDS), "Worker threads did not start");
            go.countDown();

            List<Attempt> attempts = new ArrayList<>();
            for (int i = 0; i < futures.size(); i++) {
                try {
                    futures.get(i).get(15, TimeUnit.SECONDS);
                    attempts.add(new Attempt(i, null));
                } catch (ExecutionException e) {
                    attempts.add(new Attempt(i, e.getCause()));
                } catch (TimeoutException e) {
                    fail("Attempt " + i + " did not finish in 15s: stuck waiting on a lock?");
                }
            }
            return attempts;
        } finally {
            pool.shutdownNow();
        }
    }

    private UUID assertExactlyOneWinner(List<Attempt> attempts, List<UUID> bookings) {
        List<Attempt> winners = attempts.stream().filter(Attempt::succeeded).toList();
        assertEquals(1, winners.size(), "Exactly one booking must win, got: " + attempts);
        for (Attempt attempt : attempts) {
            if (!attempt.succeeded()) {
                assertInstanceOf(SeatUnavailableException.class, attempt.error(),
                        "The loser must get SeatUnavailableException, got: " + attempt.error());
            }
        }
        return bookings.get(winners.get(0).index());
    }

    private List<Long> availableSeats(int count) {
        List<Long> ids = showtimeSeatRepository.findSeatMap(showtimeId).stream()
                .filter(ss -> ss.getStatus() == SeatStatus.AVAILABLE)
                .map(ss -> ss.getSeat().getId())
                .limit(count)
                .toList();
        assertEquals(count, ids.size(), "Not enough AVAILABLE seats in showtime " + showtimeId);
        return ids;
    }

    private ShowtimeSeat seatState(Long seatId) {
        return showtimeSeatRepository.findSeatMap(showtimeId).stream()
                .filter(ss -> ss.getSeat().getId().equals(seatId))
                .findFirst()
                .orElseThrow();
    }

    private UUID newBooking() {
        UUID id = UUID.randomUUID();
        bookingsToRelease.add(id);
        return id;
    }
}
