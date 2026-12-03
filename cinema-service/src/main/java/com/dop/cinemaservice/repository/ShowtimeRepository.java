package com.dop.cinemaservice.repository;

import com.dop.cinemaservice.entity.Showtime;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ShowtimeRepository extends JpaRepository<Showtime, Long> {
    @Query("""
            SELECT s FROM Showtime s
            JOIN FETCH s.movie
            JOIN FETCH s.room r
            JOIN FETCH r.cinema
            WHERE s.movie.id = :movieId
              AND s.startTime >= :from
              AND s.startTime < :to
            ORDER BY s.startTime
            """)
    List<Showtime> findByMovieAndStartBetween(@Param("movieId") Long movieId,
                                              @Param("from") LocalDateTime from,
                                              @Param("to") LocalDateTime to);

                                              
    @Query("""
            SELECT s FROM Showtime s
            JOIN FETCH s.movie
            JOIN FETCH s.room r
            JOIN FETCH r.cinema
            WHERE s.id = :id
            """)
    Optional<Showtime> findDetailById(@Param("id") Long id);


    @Query("""
            SELECT COUNT(s) > 0 FROM Showtime s
            WHERE s.room.id = :roomId
              AND s.startTime < :end
              AND s.endTime > :start
            """)
    boolean existsOverlapping(@Param("roomId") Long roomId,
                              @Param("start") LocalDateTime start,
                              @Param("end") LocalDateTime end);
}