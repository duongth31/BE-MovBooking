package com.dop.bookingservice.job;

import com.dop.bookingservice.config.RecoveryProperties;
import com.dop.bookingservice.entity.BookingStatus;
import com.dop.bookingservice.repository.BookingRepository;
import com.dop.bookingservice.saga.BookingSaga;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;


@Slf4j
@Component
@ConditionalOnProperty(name = "booking.recovery.enabled", havingValue = "true", matchIfMissing = true)
public class BookingRecoveryJob {

    private final BookingRepository repository;
    private final BookingSaga saga;
    private final RecoveryProperties properties;
    private final Clock clock;

    public BookingRecoveryJob(BookingRepository repository, BookingSaga saga,
                              RecoveryProperties properties, Clock clock) {
        this.repository = repository;
        this.saga = saga;
        this.properties = properties;
        this.clock = clock;
    }

    @Scheduled(fixedDelayString = "${booking.recovery.interval-ms:30000}")
    public void run() {
        Instant now = clock.instant();
        Instant stuckBefore = now.minus(properties.stuckAfter());

        each("recover pending",
                repository.findIdsByStatusAndUpdatedAtBefore(BookingStatus.PENDING, stuckBefore),
                saga::recoverPending);
        each("retry confirm",
                repository.findIdsByStatusAndUpdatedAtBefore(BookingStatus.PAID, stuckBefore),
                saga::retryConfirm);
        each("expire hold",
                repository.findIdsByStatusAndHeldUntilBefore(BookingStatus.AWAITING_PAYMENT, now),
                saga::expireHold);
    }

    // One failing booking doesnt stop the others; it is simply retried next run.
    private void each(String action, List<UUID> ids, Consumer<UUID> step) {
        for (UUID id : ids) {
            try {
                step.accept(id);
            } catch (OptimisticLockingFailureException e) {
                log.debug("{}: booking {} changed concurrently, skipping", action, id);
            } catch (RuntimeException e) {
                log.warn("{}: booking {} failed, will retry next run: {}", action, id, e.getMessage());
            }
        }
    }
}
