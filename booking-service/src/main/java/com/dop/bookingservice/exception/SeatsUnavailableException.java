package com.dop.bookingservice.exception;

/**
 * Cinema answered "no": the seats are taken (hold) or no longer held by this
 * booking (confirm). A definite business outcome: do not retry, compensate.
 */
public class SeatsUnavailableException extends RuntimeException {
    public SeatsUnavailableException(String message) {
        super(message);
    }
}
