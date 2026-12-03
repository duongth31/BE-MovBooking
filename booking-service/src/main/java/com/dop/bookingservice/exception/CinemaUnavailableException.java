package com.dop.bookingservice.exception;

/**
 * The call failed without a definite answer: cinema down, timeout, transient error.
 * The operation MAY have been applied on cinema's side. Every cinema operation is
 * idempotent per booking id, so the safe reaction is to retry the same call later.
 */
public class CinemaUnavailableException extends RuntimeException {
    public CinemaUnavailableException(String message, Throwable cause) {
        super(message, cause);
    }
}
