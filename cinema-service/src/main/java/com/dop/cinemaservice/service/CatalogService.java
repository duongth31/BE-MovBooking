package com.dop.cinemaservice.service;

import com.dop.cinemaservice.dto.CinemaResponse;
import com.dop.cinemaservice.dto.MovieResponse;
import com.dop.cinemaservice.dto.SeatMapResponse;
import com.dop.cinemaservice.dto.ShowtimeResponse;
import com.dop.cinemaservice.exception.NotFoundException;
import com.dop.cinemaservice.mapper.CatalogMapper;
import com.dop.cinemaservice.repository.CinemaRepository;
import com.dop.cinemaservice.repository.MovieRepository;
import com.dop.cinemaservice.repository.ShowtimeRepository;
import com.dop.cinemaservice.repository.ShowtimeSeatRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;


@Service
@Transactional(readOnly = true)
public class CatalogService {

    private final MovieRepository movieRepository;
    private final CinemaRepository cinemaRepository;
    private final ShowtimeRepository showtimeRepository;
    private final ShowtimeSeatRepository showtimeSeatRepository;
    private final CatalogMapper mapper;
    private final Clock clock;

    public CatalogService(MovieRepository movieRepository,
                          CinemaRepository cinemaRepository,
                          ShowtimeRepository showtimeRepository,
                          ShowtimeSeatRepository showtimeSeatRepository,
                          CatalogMapper mapper,
                          Clock clock) {
        this.movieRepository = movieRepository;
        this.cinemaRepository = cinemaRepository;
        this.showtimeRepository = showtimeRepository;
        this.showtimeSeatRepository = showtimeSeatRepository;
        this.mapper = mapper;
        this.clock = clock;
    }

    public List<MovieResponse> listMovies() {
        return movieRepository.findAll(Sort.by("title")).stream()
                .map(mapper::toResponse)
                .toList();
    }

    public List<CinemaResponse> listCinemas() {
        return cinemaRepository.findAll(Sort.by("name")).stream()
                .map(mapper::toResponse)
                .toList();
    }

    public List<ShowtimeResponse> findShowtimes(Long movieId, LocalDate date) {
        return showtimeRepository
                .findByMovieAndStartBetween(movieId, date.atStartOfDay(), date.plusDays(1).atStartOfDay())
                .stream()
                .map(mapper::toResponse)
                .toList();
    }

    public ShowtimeResponse getShowtime(Long id) {
        return showtimeRepository.findDetailById(id)
                .map(mapper::toResponse)
                .orElseThrow(() -> new NotFoundException("Showtime " + id + " not found"));
    }

    public SeatMapResponse getSeatMap(Long showtimeId) {
        if (!showtimeRepository.existsById(showtimeId)) {
            throw new NotFoundException("Showtime " + showtimeId + " not found");
        }
        Instant now = Instant.now(clock);
        List<SeatMapResponse.SeatView> seats = showtimeSeatRepository.findSeatMap(showtimeId).stream()
                .map(showtimeSeat -> mapper.toSeatView(showtimeSeat, now))
                .toList();
        return new SeatMapResponse(showtimeId, seats);
    }
}
