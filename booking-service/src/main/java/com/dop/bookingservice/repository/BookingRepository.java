package com.dop.bookingservice.repository;

import com.dop.bookingservice.entity.Booking;
import com.dop.bookingservice.entity.BookingStatus;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface BookingRepository extends JpaRepository<Booking, UUID> {

    // seatIds is a collection: without the entity graph, loading N bookings runs
    // 1 query for the bookings + N queries for their seats (N+1). The graph fetches
    // both in a single LEFT JOIN.
    @EntityGraph(attributePaths = "seatIds")
    List<Booking> findByUserIdOrderByCreatedAtDesc(UUID userId);

    // The recovery job only needs ids: each booking is then handled in its own
    // transaction, and no seat collections are loaded for nothing.
    @Query("SELECT b.id FROM Booking b WHERE b.status = :status AND b.updatedAt < :before")
    List<UUID> findIdsByStatusAndUpdatedAtBefore(@Param("status") BookingStatus status,
                                                 @Param("before") Instant before);

    @Query("SELECT b.id FROM Booking b WHERE b.status = :status AND b.heldUntil < :now")
    List<UUID> findIdsByStatusAndHeldUntilBefore(@Param("status") BookingStatus status,
                                                 @Param("now") Instant now);
}
