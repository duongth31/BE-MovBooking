package com.dop.cinemaservice.repository;

import com.dop.cinemaservice.entity.Seat;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface SeatRepository extends JpaRepository<Seat, Long> {
    List<Seat> findByRoomIdOrderByRowLabelAscSeatNumberAsc(Long roomId);

    boolean existsByRoomId(Long roomId);
}