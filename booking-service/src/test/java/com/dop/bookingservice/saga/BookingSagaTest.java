package com.dop.bookingservice.saga;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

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
import com.dop.bookingservice.repository.BookingRepository;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

/**
 * Every branch of the saga, against the real booking_db (docker compose up booking-db)
 * with cinema replaced by a mock. Cinema-service does not need to run.
 *
 * The recovery job is switched off so it cannot move bookings behind the test's back;
 * its steps are called directly instead.
 */
@SpringBootTest(properties = "booking.recovery.enabled=false")
class BookingSagaTest {

    private static final long SHOWTIME = 1L;
    private static final List<Long> SEATS = List.of(12L, 11L, 12L);   // duplicate on purpose
    private static final BigDecimal PRICE = new BigDecimal("180000.00");

    @MockitoBean
    private CinemaClient cinemaClient;

    @Autowired
    private BookingSaga saga;

    @Autowired
    private BookingRepository repository;

    private final UUID user = UUID.randomUUID();

    // ------------------------------------------------------------ happy path

    @Test
    void holdThenPaymentConfirmsTheBooking() {
        givenHoldSucceeds(Duration.ofMinutes(10));

        Booking booking = saga.start(user, SHOWTIME, SEATS);
        assertEquals(BookingStatus.AWAITING_PAYMENT, booking.getStatus());
        assertEquals(0, PRICE.compareTo(booking.getTotalPrice()), "price comes from cinema");
        assertEquals(Set.of(11L, 12L), booking.getSeatIds(), "duplicates removed");

        Booking paid = saga.onPaymentSucceeded(booking.getId());

        assertEquals(BookingStatus.CONFIRMED, paid.getStatus());
        verify(cinemaClient).confirm(eq(SHOWTIME), eq(Set.of(11L, 12L)), eq(booking.getId()));
    }

    @Test
    void repeatedPaymentCallbackIsHarmless() {
        givenHoldSucceeds(Duration.ofMinutes(10));
        UUID id = saga.start(user, SHOWTIME, SEATS).getId();

        saga.onPaymentSucceeded(id);
        Booking again = saga.onPaymentSucceeded(id);

        assertEquals(BookingStatus.CONFIRMED, again.getStatus());
        verify(cinemaClient, times(1)).confirm(anyLong(), anyCollection(), eq(id));
    }

    // ------------------------------------------------------------ hold fails

    @Test
    void seatsTakenFailsTheBooking() {
        when(cinemaClient.hold(anyLong(), anyCollection(), any(UUID.class)))
                .thenThrow(new SeatsUnavailableException("taken"));

        assertThrows(SeatsUnavailableException.class, () -> saga.start(user, SHOWTIME, SEATS));

        assertEquals(BookingStatus.FAILED, statusOf(lastHoldBookingId()));
    }

    @Test
    void unknownSeatsFailTheBookingAsBadRequest() {
        when(cinemaClient.hold(anyLong(), anyCollection(), any(UUID.class)))
                .thenThrow(new CinemaRejectedRequestException("no such seat"));

        assertThrows(InvalidBookingRequestException.class, () -> saga.start(user, SHOWTIME, SEATS));

        assertEquals(BookingStatus.FAILED, statusOf(lastHoldBookingId()));
    }

    @Test
    void cinemaDownDuringHoldLeavesPendingThenRecoveryReleasesAndFails() {
        when(cinemaClient.hold(anyLong(), anyCollection(), any(UUID.class)))
                .thenThrow(new CinemaUnavailableException("timeout", null));

        assertThrows(BookingServiceUnavailableException.class, () -> saga.start(user, SHOWTIME, SEATS));
        UUID id = lastHoldBookingId();
        assertEquals(BookingStatus.PENDING, statusOf(id), "outcome unknown: must not guess");

        // First recovery run: cinema still down -> nothing changes, retried next run.
        when(cinemaClient.release(id)).thenThrow(new CinemaUnavailableException("still down", null));
        assertThrows(CinemaUnavailableException.class, () -> saga.recoverPending(id));
        assertEquals(BookingStatus.PENDING, statusOf(id));

        // Second run: cinema is back. The hold might exist, so release it, then fail.
        doReturn(1).when(cinemaClient).release(id);
        saga.recoverPending(id);
        assertEquals(BookingStatus.FAILED, statusOf(id));
    }

    // ------------------------------------------------------------ payment fails / hold expires

    @Test
    void failedPaymentCancelsAndReleases() {
        givenHoldSucceeds(Duration.ofMinutes(10));
        UUID id = saga.start(user, SHOWTIME, SEATS).getId();

        assertEquals(BookingStatus.CANCELLED, saga.onPaymentFailed(id).getStatus());
        verify(cinemaClient).release(id);
    }

    @Test
    void cancelSucceedsEvenIfReleaseFails() {
        givenHoldSucceeds(Duration.ofMinutes(10));
        UUID id = saga.start(user, SHOWTIME, SEATS).getId();
        when(cinemaClient.release(id)).thenThrow(new CinemaUnavailableException("down", null));

        // The hold has a TTL on cinema's side, so a lost release only delays freeing the seats.
        assertEquals(BookingStatus.CANCELLED, saga.onPaymentFailed(id).getStatus());
    }

    @Test
    void expiredHoldIsCancelledAndLatePaymentIsRefused() {
        givenHoldSucceeds(Duration.ofMinutes(-1));   // already expired
        UUID id = saga.start(user, SHOWTIME, SEATS).getId();

        saga.expireHold(id);

        assertEquals(BookingStatus.CANCELLED, statusOf(id));
        assertThrows(InvalidBookingStateException.class, () -> saga.onPaymentSucceeded(id));
    }

    @Test
    void holdNotYetExpiredIsLeftAlone() {
        givenHoldSucceeds(Duration.ofMinutes(10));
        UUID id = saga.start(user, SHOWTIME, SEATS).getId();

        saga.expireHold(id);

        assertEquals(BookingStatus.AWAITING_PAYMENT, statusOf(id));
    }

    // ------------------------------------------------------------ confirm fails

    @Test
    void seatsLostAfterPaymentRequireRefund() {
        givenHoldSucceeds(Duration.ofMinutes(10));
        UUID id = saga.start(user, SHOWTIME, SEATS).getId();
        doThrow(new SeatsUnavailableException("hold gone"))
                .when(cinemaClient).confirm(anyLong(), anyCollection(), eq(id));

        assertEquals(BookingStatus.REFUND_REQUIRED, saga.onPaymentSucceeded(id).getStatus());
    }

    @Test
    void cinemaDownDuringConfirmStaysPaidThenRecoveryConfirms() {
        givenHoldSucceeds(Duration.ofMinutes(10));
        UUID id = saga.start(user, SHOWTIME, SEATS).getId();
        doThrow(new CinemaUnavailableException("timeout", null))
                .when(cinemaClient).confirm(anyLong(), anyCollection(), eq(id));

        assertEquals(BookingStatus.PAID, saga.onPaymentSucceeded(id).getStatus());

        doNothing().when(cinemaClient).confirm(anyLong(), anyCollection(), eq(id));
        saga.retryConfirm(id);

        assertEquals(BookingStatus.CONFIRMED, statusOf(id));
    }

    // ------------------------------------------------------------ helpers

    private void givenHoldSucceeds(Duration holdFor) {
        when(cinemaClient.hold(anyLong(), anyCollection(), any(UUID.class)))
                .thenReturn(new HeldSeats(Instant.now().plus(holdFor), PRICE));
    }

    /** The booking id is generated inside the saga; read it from the hold call. */
    private UUID lastHoldBookingId() {
        ArgumentCaptor<UUID> id = ArgumentCaptor.forClass(UUID.class);
        verify(cinemaClient).hold(anyLong(), anyCollection(), id.capture());
        return id.getValue();
    }

    private BookingStatus statusOf(UUID id) {
        return repository.findById(id).orElseThrow().getStatus();
    }
}
