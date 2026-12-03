package com.dop.bookingservice.client;

import com.dop.bookingservice.config.BookingProperties;
import com.dop.bookingservice.exception.CinemaRejectedRequestException;
import com.dop.bookingservice.exception.CinemaUnavailableException;
import com.dop.bookingservice.exception.SeatsUnavailableException;
import com.dop.grpc.cinema.v1.ConfirmSeatsRequest;
import com.dop.grpc.cinema.v1.HoldSeatsRequest;
import com.dop.grpc.cinema.v1.HoldSeatsResponse;
import com.dop.grpc.cinema.v1.ReleaseSeatsRequest;
import com.dop.grpc.cinema.v1.SeatReservationServiceGrpc.SeatReservationServiceBlockingStub;
import com.google.protobuf.Timestamp;
import io.grpc.Status;
import io.grpc.StatusRuntimeException;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.Collection;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;


@Slf4j
@Component
public class CinemaClient {

    private final SeatReservationServiceBlockingStub stub;
    private final Duration deadline;

    public CinemaClient(SeatReservationServiceBlockingStub stub, BookingProperties properties) {
        this.stub = stub;
        this.deadline = properties.cinemaDeadline();
    }

    public HeldSeats hold(long showtimeId, Collection<Long> seatIds, UUID bookingId) {
        HoldSeatsRequest request = HoldSeatsRequest.newBuilder()
                .setShowtimeId(showtimeId)
                .addAllSeatIds(seatIds)
                .setBookingId(bookingId.toString())
                .build();
        try {
            HoldSeatsResponse response = stubWithDeadline().holdSeats(request);
            return new HeldSeats(toInstant(response.getHeldUntil()), new BigDecimal(response.getTotalPrice()));
        } catch (StatusRuntimeException e) {
            throw translate(e, "HoldSeats", bookingId);
        }
    }

    public void confirm(long showtimeId, Collection<Long> seatIds, UUID bookingId) {
        ConfirmSeatsRequest request = ConfirmSeatsRequest.newBuilder()
                .setShowtimeId(showtimeId)
                .addAllSeatIds(seatIds)
                .setBookingId(bookingId.toString())
                .build();
        try {
            stubWithDeadline().confirmSeats(request);
        } catch (StatusRuntimeException e) {
            throw translate(e, "ConfirmSeats", bookingId);
        }
    }

    
    public int release(UUID bookingId) {
        ReleaseSeatsRequest request = ReleaseSeatsRequest.newBuilder()
                .setBookingId(bookingId.toString())
                .build();
        try {
            return stubWithDeadline().releaseSeats(request).getReleasedCount();
        } catch (StatusRuntimeException e) {
            throw translate(e, "ReleaseSeats", bookingId);
        }
    }

   
    private SeatReservationServiceBlockingStub stubWithDeadline() {
        return stub.withDeadlineAfter(deadline.toMillis(), TimeUnit.MILLISECONDS);
    }

    private static RuntimeException translate(StatusRuntimeException e, String operation, UUID bookingId) {
        Status.Code code = e.getStatus().getCode();
        String description = e.getStatus().getDescription();
        String message = operation + " for booking " + bookingId + " failed with " + code
                + (description != null ? ": " + description : "");

        return switch (code) {
            case FAILED_PRECONDITION -> {
                log.info(message);
                yield new SeatsUnavailableException(message);
            }
            case INVALID_ARGUMENT, NOT_FOUND -> {
                log.warn(message);
                yield new CinemaRejectedRequestException(message);
            }
            default -> {
                log.warn(message);
                yield new CinemaUnavailableException(message, e);
            }
        };
    }

    private static Instant toInstant(Timestamp timestamp) {
        return Instant.ofEpochSecond(timestamp.getSeconds(), timestamp.getNanos());
    }
}
