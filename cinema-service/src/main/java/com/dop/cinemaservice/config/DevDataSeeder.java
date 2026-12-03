package com.dop.cinemaservice.config;

import com.dop.cinemaservice.dto.CreateShowtimeRequest;
import com.dop.cinemaservice.entity.Cinema;
import com.dop.cinemaservice.entity.Movie;
import com.dop.cinemaservice.entity.Room;
import com.dop.cinemaservice.entity.Seat;
import com.dop.cinemaservice.repository.CinemaRepository;
import com.dop.cinemaservice.repository.MovieRepository;
import com.dop.cinemaservice.repository.RoomRepository;
import com.dop.cinemaservice.repository.SeatRepository;
import com.dop.cinemaservice.service.ShowtimeService;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.Clock;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;


@Slf4j
@Component
@Profile("dev")
@RequiredArgsConstructor
public class DevDataSeeder implements CommandLineRunner {

    private static final List<String> ROWS = List.of("A", "B", "C", "D", "E");
    private static final int SEATS_PER_ROW = 10;
    // Longest movie is 150 min + 15 min cleaning = 2h45, so 3h45 gaps never overlap.
    private static final List<LocalTime> SLOTS =
            List.of(LocalTime.of(10, 0), LocalTime.of(14, 0), LocalTime.of(19, 0));

    private final CinemaRepository cinemaRepository;
    private final RoomRepository roomRepository;
    private final SeatRepository seatRepository;
    private final MovieRepository movieRepository;
    private final ShowtimeService showtimeService;

    private static final ZoneId CINEMA_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");

    private final Clock clock;

    @Override
    @Transactional
    public void run(String... args) {
        if (cinemaRepository.count() > 0) {
            log.info("Database already has data, skipping dev seed");
            return;
        }

        List<Movie> movies = movieRepository.saveAll(List.of(
                new Movie("Chuyến Tàu Cuối", 120),
                new Movie("Mùa Hè Năm Ấy", 95),
                new Movie("Bóng Đêm Thành Phố", 150)));

        List<Cinema> cinemas = cinemaRepository.saveAll(List.of(
                new Cinema("MovBooking Quận 1", "12 Lê Lợi, Quận 1, TP.HCM"),
                new Cinema("MovBooking Quận 5", "45 An Dương Vương, Quận 5, TP.HCM")));

        List<Room> rooms = new ArrayList<>();
        for (Cinema cinema : cinemas) {
            for (int i = 1; i <= 2; i++) {
                Room room = roomRepository.save(new Room(cinema, "Phòng " + i));
                seatRepository.saveAll(createSeats(room));
                rooms.add(room);
            }
        }

        // Dev only: ClockConfig comes later (step 5); then take the date from the Clock bean.
        LocalDate tomorrow = LocalDate.now(clock.withZone(CINEMA_ZONE)).plusDays(1);
        int created = 0;
        for (int r = 0; r < rooms.size(); r++) {
            for (int s = 0; s < SLOTS.size(); s++) {
                Movie movie = movies.get((r + s) % movies.size());
                BigDecimal price = SLOTS.get(s).getHour() >= 17
                        ? new BigDecimal("110000.00")
                        : new BigDecimal("90000.00");
                showtimeService.create(new CreateShowtimeRequest(
                        movie.getId(), rooms.get(r).getId(), tomorrow.atTime(SLOTS.get(s)), price));
                created++;
            }
        }

        log.info("Dev seed done: {} cinemas, {} rooms, {} seats/room, {} movies, {} showtimes",
                cinemas.size(), rooms.size(), ROWS.size() * SEATS_PER_ROW, movies.size(), created);
    }

    private static List<Seat> createSeats(Room room) {
        List<Seat> seats = new ArrayList<>(ROWS.size() * SEATS_PER_ROW);
        for (String row : ROWS) {
            for (int number = 1; number <= SEATS_PER_ROW; number++) {
                seats.add(new Seat(room, row, number));
            }
        }
        return seats;
    }
}