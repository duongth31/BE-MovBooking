package com.dop.cinemaservice.grpc;

import com.dop.cinemaservice.exception.NotFoundException;
import com.dop.cinemaservice.exception.SeatUnavailableException;
import com.dop.cinemaservice.service.HoldResult;
import com.dop.cinemaservice.service.SeatReservationService;
import com.dop.grpc.cinema.v1.ConfirmSeatsRequest;
import com.dop.grpc.cinema.v1.ConfirmSeatsResponse;
import com.dop.grpc.cinema.v1.HoldSeatsRequest;
import com.dop.grpc.cinema.v1.HoldSeatsResponse;
import com.dop.grpc.cinema.v1.ReleaseSeatsRequest;
import com.dop.grpc.cinema.v1.ReleaseSeatsResponse;
import com.dop.grpc.cinema.v1.SeatReservationServiceGrpc;
import com.google.protobuf.Timestamp;
import io.grpc.Status;
import io.grpc.StatusRuntimeException;
import io.grpc.stub.StreamObserver;
import java.time.Instant;
import java.util.UUID;
import lombok.extern.slf4j.Slf4j;
import org.springframework.grpc.server.service.GrpcService;


@Slf4j
@GrpcService
public class SeatReservationGrpcService
        extends SeatReservationServiceGrpc.SeatReservationServiceImplBase {

    private final SeatReservationService seatReservationService;

    public SeatReservationGrpcService(SeatReservationService seatReservationService) {
        this.seatReservationService = seatReservationService;
    }

    @Override
    public void holdSeats(HoldSeatsRequest request,
                          StreamObserver<HoldSeatsResponse> responseObserver) {
        try {
            HoldResult result = seatReservationService.hold(
                    request.getShowtimeId(),
                    request.getSeatIdsList(),
                    parseBookingId(request.getBookingId()));

            responseObserver.onNext(HoldSeatsResponse.newBuilder()
                    .setHeldUntil(toTimestamp(result.heldUntil()))
                    .setTotalPrice(result.totalPrice().toPlainString())
                    .build());
            responseObserver.onCompleted();
        } catch (RuntimeException e) {
            responseObserver.onError(toStatus(e, "HoldSeats"));
        }
    }

    @Override
    public void confirmSeats(ConfirmSeatsRequest request,
                             StreamObserver<ConfirmSeatsResponse> responseObserver) {
        try {
            seatReservationService.confirm(
                    request.getShowtimeId(),
                    request.getSeatIdsList(),
                    parseBookingId(request.getBookingId()));

            responseObserver.onNext(ConfirmSeatsResponse.getDefaultInstance());
            responseObserver.onCompleted();
        } catch (RuntimeException e) {
            responseObserver.onError(toStatus(e, "ConfirmSeats"));
        }
    }

    @Override
    public void releaseSeats(ReleaseSeatsRequest request,
                             StreamObserver<ReleaseSeatsResponse> responseObserver) {
        try {
            int released = seatReservationService.release(parseBookingId(request.getBookingId()));

            responseObserver.onNext(ReleaseSeatsResponse.newBuilder()
                    .setReleasedCount(released)
                    .build());
            responseObserver.onCompleted();
        } catch (RuntimeException e) {
            responseObserver.onError(toStatus(e, "ReleaseSeats"));
        }
    }


    private static UUID parseBookingId(String bookingId) {
        return UUID.fromString(bookingId);
    }

    private static Timestamp toTimestamp(Instant instant) {
        return Timestamp.newBuilder()
                .setSeconds(instant.getEpochSecond())
                .setNanos(instant.getNano())
                .build();
    }

    private static StatusRuntimeException toStatus(RuntimeException e, String method) {
        Status status;
        if (e instanceof SeatUnavailableException) {
            status = Status.FAILED_PRECONDITION;
        } else if (e instanceof NotFoundException) {
            status = Status.NOT_FOUND;
        } else if (e instanceof IllegalArgumentException) {
            status = Status.INVALID_ARGUMENT;
        } else {
            log.error("{} failed unexpectedly", method, e);
            return Status.INTERNAL.withDescription("Internal error").asRuntimeException();
        }
        log.info("{} rejected: {} - {}", method, status.getCode(), e.getMessage());
        return status.withDescription(e.getMessage()).asRuntimeException();
    }
}