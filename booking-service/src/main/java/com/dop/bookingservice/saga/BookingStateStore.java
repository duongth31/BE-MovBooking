package com.dop.bookingservice.saga;

import com.dop.bookingservice.client.HeldSeats;
import com.dop.bookingservice.entity.Booking;
import com.dop.bookingservice.exception.NotFoundException;
import com.dop.bookingservice.repository.BookingRepository;
import java.time.Clock;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Every saga state change, each in its own short transaction.
 *
 * Kept as a separate bean from BookingSaga on purpose: @Transactional works through
 * a proxy, so a call from BookingSaga into this bean goes through the proxy and the
 * transaction really commits when the method returns. If these methods lived inside
 * BookingSaga, this.markHeld(...) would bypass the proxy (self-invocation) and
 * silently run without a transaction.
 *
 * No method here calls cinema: a database transaction is never held open across a
 * network call.
 */
@Component
public class BookingStateStore {

    private final BookingRepository repository;
    private final Clock clock;

    public BookingStateStore(BookingRepository repository, Clock clock) {
        this.repository = repository;
        this.clock = clock;
    }

    @Transactional
    public Booking createPending(UUID userId, long showtimeId, Collection<Long> seatIds) {
        return repository.save(Booking.pending(userId, showtimeId, seatIds, clock.instant()));
    }

    @Transactional(readOnly = true)
    public Booking get(UUID bookingId) {
        return repository.findById(bookingId)
                .orElseThrow(() -> new NotFoundException("Booking " + bookingId + " not found"));
    }

    @Transactional(readOnly = true)
    public List<Booking> findByUser(UUID userId) {
        return repository.findByUserIdOrderByCreatedAtDesc(userId);
    }

    @Transactional
    public Booking markHeld(UUID bookingId, HeldSeats held) {
        return change(bookingId, b -> b.seatsHeld(held.heldUntil(), held.totalPrice(), clock.instant()));
    }

    @Transactional
    public Booking markFailed(UUID bookingId, String reason) {
        return change(bookingId, b -> b.failed(reason, clock.instant()));
    }

    @Transactional
    public Booking markPaid(UUID bookingId) {
        return change(bookingId, b -> b.paid(clock.instant()));
    }

    @Transactional
    public Booking markCancelled(UUID bookingId, String reason) {
        return change(bookingId, b -> b.cancelled(reason, clock.instant()));
    }

    @Transactional
    public Booking markConfirmed(UUID bookingId) {
        return change(bookingId, b -> b.confirmed(clock.instant()));
    }

    @Transactional
    public Booking markRefundRequired(UUID bookingId, String reason) {
        return change(bookingId, b -> b.refundRequired(reason, clock.instant()));
    }

    // Load, apply the transition, and let dirty checking write it at commit.
    // @Version turns a concurrent change into OptimisticLockingFailureException
    // instead of a lost update.
    private Booking change(UUID bookingId, Consumer<Booking> transition) {
        Booking booking = get(bookingId);
        transition.accept(booking);
        return booking;
    }
}
