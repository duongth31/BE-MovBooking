package com.dop.cinemaservice.repository;

import com.dop.cinemaservice.entity.Cinema;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CinemaRepository extends JpaRepository<Cinema, Long> {
    
}
