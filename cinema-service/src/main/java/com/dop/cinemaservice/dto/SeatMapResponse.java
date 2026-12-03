package com.dop.cinemaservice.dto;

import java.util.List;

public record SeatMapResponse(Long showtimeId, List<SeatView> seats) {

    public record SeatView(Long seatId, String rowLabel, int seatNumber, Availability status) {
    }

    public enum Availability {
        AVAILABLE,
        UNAVAILABLE
    }
}
