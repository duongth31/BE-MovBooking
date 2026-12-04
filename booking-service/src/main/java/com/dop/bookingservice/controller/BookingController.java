package com.dop.bookingservice.controller;

import com.dop.bookingservice.dto.BookingResponse;
import com.dop.bookingservice.dto.CreateBookingRequest;
import com.dop.bookingservice.entity.Booking;
import com.dop.bookingservice.exception.NotFoundException;
import com.dop.bookingservice.mapper.BookingMapper;
import com.dop.bookingservice.saga.BookingSaga;
import com.dop.bookingservice.saga.BookingStateStore;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;


@RestController
@RequestMapping("/api/bookings")
public class BookingController {

    static final String USER_HEADER = "X-User-Id";

    private final BookingSaga saga;
    private final BookingStateStore store;

    public BookingController(BookingSaga saga, BookingStateStore store) {
        this.saga = saga;
        this.store = store;
    }

    @PostMapping
    public ResponseEntity<BookingResponse> create(@RequestHeader(USER_HEADER) UUID userId,
                                                  @Valid @RequestBody CreateBookingRequest request) {
        Booking booking = saga.start(userId, request.showtimeId(), request.seatIds());
        return ResponseEntity
                .created(URI.create("/api/bookings/" + booking.getId()))
                .body(BookingMapper.toResponse(booking));
    }

    @GetMapping
    public List<BookingResponse> list(@RequestHeader(USER_HEADER) UUID userId) {
        return store.findByUser(userId).stream()
                .map(BookingMapper::toResponse)
                .toList();
    }

    @GetMapping("/{id}")
    public BookingResponse get(@RequestHeader(USER_HEADER) UUID userId, @PathVariable UUID id) {
        Booking booking = store.get(id);
        if (!booking.getUserId().equals(userId)) {
            throw new NotFoundException("Booking " + id + " not found");
        }
        return BookingMapper.toResponse(booking);
    }
}
