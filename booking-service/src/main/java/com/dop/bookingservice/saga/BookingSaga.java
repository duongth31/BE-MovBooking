package com.dop.bookingservice.saga;

import com.dop.bookingservice.client.CinemaClient;
import com.dop.bookingservice.client.HeldSeats;
import com.dop.bookingservice.entity.Booking;
import com.dop.bookingservice.entity.BookingStatus;
import com.dop.bookingservice.exception.BookingServiceUnavailableException;
import com.dop.bookingservice.exception.CinemaRejectedRequestException;
import com.dop.bookingservice.exception.CinemaUnavailableException;
import com.dop.bookingservice.exception.InvalidBookingRequestException;
import com.dop.bookingservice.exception.InvalidBookingStateException;
import com.dop.bookingservice.exception.SeatsUnavailableException;
import java.time.Clock;
import java.util.Collection;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;


@Slf4j
@Service
public class BookingSaga {

    private final CinemaClient cinemaClient;
    private final BookingStateStore store;
    private final Clock clock;

    public BookingSaga(CinemaClient cinemaClient, BookingStateStore store, Clock clock) {
        this.cinemaClient = cinemaClient;
        this.store = store;
        this.clock = clock;
    }

    // step 1: hold

    public Booking start(UUID userId, long showtimeId, Collection<Long> requestedSeatIds) {
        Set<Long> seatIds = new TreeSet<>(requestedSeatIds);
        Booking booking = store.createPending(userId, showtimeId, seatIds);
        UUID id = booking.getId();

        HeldSeats held;
        try {
            held = cinemaClient.hold(showtimeId, seatIds, id);
        } catch (SeatsUnavailableException e) {
            store.markFailed(id, "Seats are no longer available");
            throw new SeatsUnavailableException("One or more seats are no longer available");
        } catch (CinemaRejectedRequestException e) {
            store.markFailed(id, "Cinema rejected the request");
            throw new InvalidBookingRequestException("Unknown showtime or seats");
        } catch (CinemaUnavailableException e) {
            throw new BookingServiceUnavailableException("Cinema is not responding, please try again in a moment", e);
        }
        return store.markHeld(id, held);
    }

    // step 2: payment result

    public Booking onPaymentSucceeded(UUID bookingId) {
        Booking booking = store.get(bookingId);
        return switch (booking.getStatus()) {
            case AWAITING_PAYMENT -> confirmSeats(store.markPaid(bookingId));
            case PAID -> confirmSeats(booking);
            case CONFIRMED, REFUND_REQUIRED -> booking;
            default -> throw new InvalidBookingStateException("Booking " + bookingId + " is " + booking.getStatus() + ", payment cannot be applied");
        };
    }

    public Booking onPaymentFailed(UUID bookingId) {
        Booking booking = store.get(bookingId);
        return switch (booking.getStatus()) {
            case AWAITING_PAYMENT -> cancel(bookingId, "Payment failed");
            case CANCELLED -> booking;
            default -> throw new InvalidBookingStateException(
                    "Booking " + bookingId + " is " + booking.getStatus() + ", payment failure cannot be applied");
        };
    }

    // step 3: confirm

    private Booking confirmSeats(Booking booking) {
        UUID id = booking.getId();
        try {
            cinemaClient.confirm(booking.getShowtimeId(), booking.getSeatIds(), id);
        } catch (SeatsUnavailableException | CinemaRejectedRequestException e) {
            log.warn("Booking {} paid but seats could not be confirmed: {}", id, e.getMessage());
            return store.markRefundRequired(id, "Paid, but the seats could not be confirmed");
        } catch (CinemaUnavailableException e) {
            log.warn("Confirm for booking {} has an unknown outcome, will retry", id);
            return booking;
        }
        return store.markConfirmed(id);
    }

    // compensation

    private Booking cancel(UUID bookingId, String reason) {
        Booking cancelled = store.markCancelled(bookingId, reason);
        releaseQuietly(bookingId);
        return cancelled;
    }

    private void releaseQuietly(UUID bookingId) {
        try {
            cinemaClient.release(bookingId);
        } catch (RuntimeException e) {
            log.warn("Could not release seats of booking {}; the hold will expire on its own", bookingId);
        }
    }

    // recovery (called by the job)

    /** PENDING for too long: the hold call never got an answer. */
    public void recoverPending(UUID bookingId) {
        if (store.get(bookingId).getStatus() != BookingStatus.PENDING) {
            return;
        }
        cinemaClient.release(bookingId);
        store.markFailed(bookingId, "Cinema did not answer in time");
    }

    /** PAID for too long: the confirm call never got an answer. */
    public void retryConfirm(UUID bookingId) {
        Booking booking = store.get(bookingId);
        if (booking.getStatus() == BookingStatus.PAID) {
            confirmSeats(booking);
        }
    }

    /** Still AWAITING_PAYMENT after the hold expired. */
    public void expireHold(UUID bookingId) {
        Booking booking = store.get(bookingId);
        if (booking.getStatus() == BookingStatus.AWAITING_PAYMENT && booking.holdExpired(clock.instant())) {
            cancel(bookingId, "Payment not received before the hold expired");
        }
    }
}
