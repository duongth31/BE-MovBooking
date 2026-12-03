package com.dop.cinemaservice.service;

import com.dop.cinemaservice.config.CinemaProperties;
import com.dop.cinemaservice.dto.CreateShowtimeRequest;
import com.dop.cinemaservice.entity.Movie;
import com.dop.cinemaservice.entity.Room;
import com.dop.cinemaservice.entity.Seat;
import com.dop.cinemaservice.entity.Showtime;
import com.dop.cinemaservice.entity.ShowtimeSeat;
import com.dop.cinemaservice.exception.NotFoundException;
import com.dop.cinemaservice.exception.ShowtimeConflictException;
import com.dop.cinemaservice.repository.MovieRepository;
import com.dop.cinemaservice.repository.RoomRepository;
import com.dop.cinemaservice.repository.SeatRepository;
import com.dop.cinemaservice.repository.ShowtimeRepository;
import com.dop.cinemaservice.repository.ShowtimeSeatRepository;
import java.time.LocalDateTime;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
public class ShowtimeService {

    private final RoomRepository roomRepository;
    private final MovieRepository movieRepository;
    private final ShowtimeRepository showtimeRepository;
    private final SeatRepository seatRepository;
    private final ShowtimeSeatRepository showtimeSeatRepository;
    private final CinemaProperties properties;

    @Transactional
    public Showtime create(CreateShowtimeRequest request) {
        // 1. Lock the room first. Concurrent creates for the same room wait here,
        //    so the overlap check below sees every showtime committed before it.
        Room room = roomRepository.findByIdForUpdate(request.roomId())
                .orElseThrow(() -> new NotFoundException("Room " + request.roomId() + " not found"));

        // 2.
        Movie movie = movieRepository.findById(request.movieId())
                .orElseThrow(() -> new NotFoundException("Movie " + request.movieId() + " not found"));

        // 3. The room is busy until the movie ends and the room has been cleaned.
        LocalDateTime start = request.startTime();
        LocalDateTime end = start
                .plusMinutes(movie.getDurationMinutes())
                .plus(properties.cleaningBuffer());

        // 4.
        if (showtimeRepository.existsOverlapping(room.getId(), start, end)) {
            throw new ShowtimeConflictException(
                    "Room " + room.getId() + " already has a showtime between " + start + " and " + end);
        }

        // 5.
        Showtime showtime = showtimeRepository.save(
                new Showtime(movie, room, start, end, request.price()));

   
        List<Seat> seats = seatRepository.findByRoomIdOrderByRowLabelAscSeatNumberAsc(room.getId());
        if (seats.isEmpty()) {
            throw new IllegalStateException("Room " + room.getId() + " has no seats");
        }
        List<ShowtimeSeat> showtimeSeats = seats.stream()
                .map(seat -> new ShowtimeSeat(showtime, seat))
                .toList();
        showtimeSeatRepository.saveAll(showtimeSeats);

        log.info("Created showtime {} (movie {}, room {}, {} - {}, {} seats)",
                showtime.getId(), movie.getId(), room.getId(), start, end, seats.size());
        return showtime;
    }
}