package com.dop.cinemaservice.repository;

import com.dop.cinemaservice.entity.ShowtimeSeat;
import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;


public interface ShowtimeSeatRepository extends JpaRepository<ShowtimeSeat, Long> {

    @Query("""
            SELECT ss FROM ShowtimeSeat ss
            JOIN FETCH ss.seat s
            WHERE ss.showtime.id = :showtimeId
            ORDER BY s.rowLabel, s.seatNumber
            """)
    List<ShowtimeSeat> findSeatMap(@Param("showtimeId") Long showtimeId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT ss FROM ShowtimeSeat ss
            WHERE ss.showtime.id = :showtimeId
              AND ss.seat.id IN :seatIds
            ORDER BY ss.id
            """)
    List<ShowtimeSeat> lockSeats(@Param("showtimeId") Long showtimeId,
                                 @Param("seatIds") Collection<Long> seatIds);

                                 
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            UPDATE ShowtimeSeat ss
            SET ss.status = com.dop.cinemaservice.entity.SeatStatus.HELD,
                ss.bookingId = :bookingId,
                ss.heldUntil = :heldUntil
            WHERE ss.showtime.id = :showtimeId
              AND ss.seat.id IN :seatIds
              AND (ss.status = com.dop.cinemaservice.entity.SeatStatus.AVAILABLE
                   OR (ss.status = com.dop.cinemaservice.entity.SeatStatus.HELD
                       AND (ss.bookingId = :bookingId OR ss.heldUntil < :now)))
            """)
    int holdSeats(@Param("showtimeId") Long showtimeId,
                  @Param("seatIds") Collection<Long> seatIds,
                  @Param("bookingId") UUID bookingId,
                  @Param("heldUntil") Instant heldUntil,
                  @Param("now") Instant now);


    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            UPDATE ShowtimeSeat ss
            SET ss.status = com.dop.cinemaservice.entity.SeatStatus.BOOKED,
                ss.heldUntil = NULL
            WHERE ss.showtime.id = :showtimeId
              AND ss.seat.id IN :seatIds
              AND ss.bookingId = :bookingId
              AND ss.status IN (com.dop.cinemaservice.entity.SeatStatus.HELD,
                                com.dop.cinemaservice.entity.SeatStatus.BOOKED)
            """)
    int bookSeats(@Param("showtimeId") Long showtimeId,
                  @Param("seatIds") Collection<Long> seatIds,
                  @Param("bookingId") UUID bookingId);

    

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            UPDATE ShowtimeSeat ss
            SET ss.status = com.dop.cinemaservice.entity.SeatStatus.AVAILABLE,
                ss.bookingId = NULL,
                ss.heldUntil = NULL
            WHERE ss.bookingId = :bookingId
            AND ss.status = com.dop.cinemaservice.entity.SeatStatus.HELD
            """)
    int releaseByBooking(@Param("bookingId") UUID bookingId);


    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            UPDATE ShowtimeSeat ss
            SET ss.status = com.dop.cinemaservice.entity.SeatStatus.AVAILABLE,
                ss.bookingId = NULL,
                ss.heldUntil = NULL
            WHERE ss.status = com.dop.cinemaservice.entity.SeatStatus.HELD
              AND ss.heldUntil < :now
            """)
    int releaseExpired(@Param("now") Instant now);
}