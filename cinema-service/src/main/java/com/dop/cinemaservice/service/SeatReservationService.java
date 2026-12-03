package com.dop.cinemaservice.service;

import com.dop.cinemaservice.config.CinemaProperties;
import com.dop.cinemaservice.entity.Showtime;
import com.dop.cinemaservice.entity.ShowtimeSeat;
import com.dop.cinemaservice.exception.NotFoundException;
import com.dop.cinemaservice.exception.SeatUnavailableException;
import com.dop.cinemaservice.repository.ShowtimeRepository;
import com.dop.cinemaservice.repository.ShowtimeSeatRepository;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;


@Slf4j
@Service
@RequiredArgsConstructor
public class SeatReservationService {

    private final ShowtimeRepository showtimeRepository;
    private final ShowtimeSeatRepository showtimeSeatRepository;
    private final CinemaProperties properties;
    private final Clock clock;

 
    @Transactional
    public HoldResult hold(Long showtimeId, Collection<Long> seatIds, UUID bookingId) {
        Objects.requireNonNull(bookingId, "bookingId must not be null");
        Set<Long> ids = distinctSeatIds(seatIds);

        // Cinema is the source of truth for price: booking-service never sends one.
        Showtime showtime = showtimeRepository.findById(showtimeId)
                .orElseThrow(() -> new NotFoundException("Showtime " + showtimeId + " not found"));

        // Lock rows in id order first (prevents deadlocks between concurrent holds),
        // and catch seat ids that don't belong to this showtime: that is a bad
        // request, not "someone else took the seat".
        lockAndCheckExist(showtimeId, ids);

        Instant now = Instant.now(clock);
        Instant heldUntil = now.plus(properties.seatHoldDuration());

        int updated = showtimeSeatRepository.holdSeats(showtimeId, ids, bookingId, heldUntil, now);
        if (updated != ids.size()) {
            throw new SeatUnavailableException(
                    "Only " + updated + " of " + ids.size() + " seats are available for showtime " + showtimeId);
        }

        BigDecimal totalPrice = showtime.getPrice().multiply(BigDecimal.valueOf(ids.size()));
        log.info("Booking {} held seats {} of showtime {} until {}", bookingId, ids, showtimeId, heldUntil);
        return new HoldResult(heldUntil, totalPrice);
    }

    /**
     * Turns the booking's held seats into BOOKED after payment succeeded.
     * A short count means the hold was lost (expired and taken by another
     * booking): booking-service must refund.
     */
    @Transactional
    public void confirm(Long showtimeId, Collection<Long> seatIds, UUID bookingId) {
        Objects.requireNonNull(bookingId, "bookingId must not be null");
        Set<Long> ids = distinctSeatIds(seatIds);

        // Same lock order as hold(): a confirm racing a hold that steals an expired
        // seat must queue, not deadlock.
        lockAndCheckExist(showtimeId, ids);

        int updated = showtimeSeatRepository.bookSeats(showtimeId, ids, bookingId);
        if (updated != ids.size()) {
            throw new SeatUnavailableException(
                    "Booking " + bookingId + " no longer holds " + (ids.size() - updated)
                            + " of " + ids.size() + " seats of showtime " + showtimeId);
        }
        log.info("Booking {} confirmed seats {} of showtime {}", bookingId, ids, showtimeId);
    }

    /**
     * Compensation: frees every seat held by this booking.
     * Nothing to release (already released, never held) is success, returning 0.
     */
    @Transactional
    public int release(UUID bookingId) {
        Objects.requireNonNull(bookingId, "bookingId must not be null");
        int released = showtimeSeatRepository.releaseByBooking(bookingId);
        log.info("Booking {} released {} seats", bookingId, released);
        return released;
    }

    private static Set<Long> distinctSeatIds(Collection<Long> seatIds) {
        if (seatIds == null || seatIds.isEmpty()) {
            throw new IllegalArgumentException("seatIds must not be empty");
        }
        if (seatIds.stream().anyMatch(Objects::isNull)) {
            throw new IllegalArgumentException("seatIds must not contain null");
        }
        return new TreeSet<>(seatIds);
    }

    private void lockAndCheckExist(Long showtimeId, Set<Long> ids) {
        List<ShowtimeSeat> locked = showtimeSeatRepository.lockSeats(showtimeId, ids);
        if (locked.size() != ids.size()) {
            Set<Long> found = locked.stream()
                    .map(ss -> ss.getSeat().getId())
                    .collect(Collectors.toSet());
            Set<Long> missing = new TreeSet<>(ids);
            missing.removeAll(found);
            throw new NotFoundException("Seats " + missing + " not found in showtime " + showtimeId);
        }
    }
}