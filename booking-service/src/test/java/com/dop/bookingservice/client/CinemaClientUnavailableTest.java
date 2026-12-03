package com.dop.bookingservice.client;

import static org.junit.jupiter.api.Assertions.assertThrows;

import com.dop.bookingservice.config.BookingProperties;
import com.dop.bookingservice.exception.CinemaUnavailableException;
import com.dop.grpc.cinema.v1.SeatReservationServiceGrpc;
import io.grpc.ManagedChannel;
import io.grpc.ManagedChannelBuilder;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Plain unit test, no Spring and no cinema needed: points the client at a port
 * where nothing listens and checks that "no answer" becomes CinemaUnavailableException.
 */
class CinemaClientUnavailableTest {

    private ManagedChannel channel;
    private CinemaClient client;

    @BeforeEach
    void setUp() {
        channel = ManagedChannelBuilder.forAddress("localhost", 1).usePlaintext().build();
        client = new CinemaClient(
                SeatReservationServiceGrpc.newBlockingStub(channel),
                new BookingProperties(Duration.ofSeconds(2)));
    }

    @AfterEach
    void tearDown() {
        channel.shutdownNow();
    }

    @Test
    void holdWithoutAnAnswerIsUnavailable() {
        assertThrows(CinemaUnavailableException.class,
                () -> client.hold(1L, List.of(1L), UUID.randomUUID()));
    }

    @Test
    void releaseWithoutAnAnswerIsUnavailable() {
        assertThrows(CinemaUnavailableException.class,
                () -> client.release(UUID.randomUUID()));
    }
}
