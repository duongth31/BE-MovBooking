package com.dop.bookingservice.client;

import com.dop.bookingservice.exception.CinemaUnavailableException;
import java.time.Duration;
import java.util.UUID;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

/**
 * Opens the gRPC connection to cinema-service at startup.
 *
 * gRPC channels connect lazily, on the first call, and that first connection
 * (Netty class loading, name resolution, TCP + HTTP/2 handshake on a cold JVM)
 * can take longer than the per-call deadline. Without a warm-up, the first
 * customer after a deploy would get a timeout.
 *
 * Never fails startup: booking-service must be able to start while cinema is down.
 */
@Slf4j
@Component
public class CinemaConnectionWarmup implements ApplicationRunner {

    /**
     * No real booking uses this id, and ReleaseSeats is idempotent, so the call
     * changes nothing on cinema's side. The proto has no read-only call to use instead.
     */
    static final UUID WARMUP_BOOKING_ID = new UUID(0L, 0L);

    private static final int MAX_ATTEMPTS = 3;
    private static final Duration PAUSE_BETWEEN_ATTEMPTS = Duration.ofSeconds(1);

    private final CinemaClient cinemaClient;

    public CinemaConnectionWarmup(CinemaClient cinemaClient) {
        this.cinemaClient = cinemaClient;
    }

    @Override
    public void run(ApplicationArguments args) throws InterruptedException {
        for (int attempt = 1; attempt <= MAX_ATTEMPTS; attempt++) {
            try {
                cinemaClient.release(WARMUP_BOOKING_ID);
                log.info("gRPC connection to cinema-service is ready (attempt {})", attempt);
                return;
            } catch (CinemaUnavailableException e) {
                // A timeout here does not stop the connection attempt: gRPC keeps
                // connecting in the background, so the next attempt usually succeeds.
                if (attempt < MAX_ATTEMPTS) {
                    Thread.sleep(PAUSE_BETWEEN_ATTEMPTS.toMillis());
                }
            } catch (RuntimeException e) {
                log.warn("Unexpected answer while warming up the cinema connection, continuing startup", e);
                return;
            }
        }
        log.warn("cinema-service not reachable after {} attempts; starting anyway, "
                + "the first cinema calls may be slow or fail", MAX_ATTEMPTS);
    }
}
