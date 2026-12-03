package com.dop.cinemaservice.controller;

import com.dop.cinemaservice.dto.CinemaResponse;
import com.dop.cinemaservice.dto.MovieResponse;
import com.dop.cinemaservice.dto.SeatMapResponse;
import com.dop.cinemaservice.dto.ShowtimeResponse;
import com.dop.cinemaservice.service.CatalogService;
import java.time.LocalDate;
import java.util.List;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class CatalogController {

    private final CatalogService catalogService;

    public CatalogController(CatalogService catalogService) {
        this.catalogService = catalogService;
    }

    @GetMapping("/movies")
    public List<MovieResponse> movies() {
        return catalogService.listMovies();
    }

    @GetMapping("/cinemas")
    public List<CinemaResponse> cinemas() {
        return catalogService.listCinemas();
    }

    /** Example: GET /api/showtimes?movieId=1&date=2026-12-04 */
    @GetMapping("/showtimes")
    public List<ShowtimeResponse> showtimes(
            @RequestParam Long movieId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return catalogService.findShowtimes(movieId, date);
    }

    @GetMapping("/showtimes/{id}")
    public ShowtimeResponse showtime(@PathVariable Long id) {
        return catalogService.getShowtime(id);
    }

    @GetMapping("/showtimes/{id}/seats")
    public SeatMapResponse seatMap(@PathVariable Long id) {
        return catalogService.getSeatMap(id);
    }
}
