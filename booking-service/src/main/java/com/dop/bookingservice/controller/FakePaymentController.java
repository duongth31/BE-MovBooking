package com.dop.bookingservice.controller;

import com.dop.bookingservice.dto.BookingResponse;
import com.dop.bookingservice.mapper.BookingMapper;
import com.dop.bookingservice.saga.BookingSaga;
import java.util.UUID;
import org.springframework.context.annotation.Profile;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Dev-only stand-in for the payment provider's callback (webhook), until
 * payment-service exists. Like a real webhook it carries no user id, only the booking.
 */
@Profile("dev")
@RestController
@RequestMapping("/api/bookings/{id}/fake-payment")
public class FakePaymentController {

    public enum Outcome { SUCCESS, FAILURE }

    private final BookingSaga saga;

    public FakePaymentController(BookingSaga saga) {
        this.saga = saga;
    }

    @PostMapping
    public BookingResponse pay(@PathVariable UUID id, @RequestParam Outcome outcome) {
        return BookingMapper.toResponse(switch (outcome) {
            case SUCCESS -> saga.onPaymentSucceeded(id);
            case FAILURE -> saga.onPaymentFailed(id);
        });
    }
}
