package com.dop.bookingservice.exception;

/**
 * Cinema says the request itself is wrong (unknown showtime/seat, malformed id).
 * Retrying the same request can never succeed.
 */
public class CinemaRejectedRequestException extends RuntimeException {
    public CinemaRejectedRequestException(String message) {
        super(message);
    }
}
