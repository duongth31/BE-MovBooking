package com.dop.cinemaservice.mapper;

import com.dop.cinemaservice.dto.CinemaResponse;
import com.dop.cinemaservice.dto.MovieResponse;
import com.dop.cinemaservice.dto.SeatMapResponse.Availability;
import com.dop.cinemaservice.dto.SeatMapResponse.SeatView;
import com.dop.cinemaservice.dto.ShowtimeResponse;
import com.dop.cinemaservice.entity.Cinema;
import com.dop.cinemaservice.entity.Movie;
import com.dop.cinemaservice.entity.Room;
import com.dop.cinemaservice.entity.SeatStatus;
import com.dop.cinemaservice.entity.Showtime;
import com.dop.cinemaservice.entity.ShowtimeSeat;
import java.time.Instant;
import org.springframework.stereotype.Component;


@Component
public class CatalogMapper {

    public MovieResponse toResponse(Movie movie) {
        return new MovieResponse(movie.getId(), movie.getTitle(), movie.getDurationMinutes());
    }

    public CinemaResponse toResponse(Cinema cinema) {
        return new CinemaResponse(cinema.getId(), cinema.getName(), cinema.getAddress());
    }

    public ShowtimeResponse toResponse(Showtime showtime) {
        Movie movie = showtime.getMovie();
        Room room = showtime.getRoom();
        Cinema cinema = room.getCinema();
        return new ShowtimeResponse(
                showtime.getId(),
                movie.getId(),
                movie.getTitle(),
                cinema.getId(),
                cinema.getName(),
                room.getName(),
                showtime.getStartTime(),
                showtime.getEndTime(),
                showtime.getPrice());
    }

    public SeatView toSeatView(ShowtimeSeat showtimeSeat, Instant now) {
        return new SeatView(
                showtimeSeat.getSeat().getId(),
                showtimeSeat.getSeat().getRowLabel(),
                showtimeSeat.getSeat().getSeatNumber(),
                isAvailable(showtimeSeat, now) ? Availability.AVAILABLE : Availability.UNAVAILABLE);
    }


    private static boolean isAvailable(ShowtimeSeat showtimeSeat, Instant now) {
        return switch (showtimeSeat.getStatus()) {
            case AVAILABLE -> true;
            case HELD -> showtimeSeat.getHeldUntil() != null && showtimeSeat.getHeldUntil().isBefore(now);
            case BOOKED -> false;
        };
    }
}
