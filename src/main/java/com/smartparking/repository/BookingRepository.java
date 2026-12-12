package com.smartparking.repository;

import com.smartparking.entity.Booking;
import com.smartparking.entity.enums.BookingStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

/**
 * Spring Data JPA Repository for 'bookings' table.
 * Handles overlap queries (with 30-min buffer), check-in lookups, and no-show expiration queries.
 */
public interface BookingRepository extends JpaRepository<Booking, Long> {

    Optional<Booking> findByBookingCodeIgnoreCase(String bookingCode);

    /**
     * Finds the active (RESERVED or CHECKED_IN) booking for a vehicle, ordered newest first.
     */
    List<Booking> findByVehicleNumberIgnoreCaseAndStatusInOrderByScheduledStartDesc(
            String vehicleNumber, Collection<BookingStatus> statuses);

    List<Booking> findAllByOrderByCreatedAtDesc();

    List<Booking> findByScheduledStartBetweenOrderByScheduledStartAsc(
            LocalDateTime dayStart, LocalDateTime dayEnd);

    List<Booking> findByStatusInAndScheduledStartBetweenOrderByScheduledStartAsc(
            Collection<BookingStatus> statuses, LocalDateTime dayStart, LocalDateTime dayEnd);

    /**
     * Double-Booking Prevention Query:
     * Checks whether any RESERVED or CHECKED_IN booking on the given slot overlaps
     * the requested time window [reqStart, reqEnd].
     *
     * Because existing bookings store effectiveStart = scheduledStart - 30 min
     * and effectiveEnd = scheduledEnd + 30 min, this automatically enforces the 30-min buffer!
     */
    @Query("SELECT b FROM Booking b " +
           "WHERE b.slot.id = :slotId " +
           "AND b.status IN :activeStatuses " +
           "AND b.effectiveStart < :reqEnd " +
           "AND b.effectiveEnd > :reqStart")
    List<Booking> findOverlappingBookingsForSlot(
            @Param("slotId") Long slotId,
            @Param("activeStatuses") Collection<BookingStatus> activeStatuses,
            @Param("reqStart") LocalDateTime reqStart,
            @Param("reqEnd") LocalDateTime reqEnd);

    /**
     * Prevents the same vehicle from creating two overlapping advance reservations.
     */
    @Query("SELECT b FROM Booking b " +
           "WHERE UPPER(b.vehicleNumber) = UPPER(:vehicleNumber) " +
           "AND b.status IN :activeStatuses " +
           "AND b.effectiveStart < :reqEnd " +
           "AND b.effectiveEnd > :reqStart")
    List<Booking> findOverlappingBookingsForVehicle(
            @Param("vehicleNumber") String vehicleNumber,
            @Param("activeStatuses") Collection<BookingStatus> activeStatuses,
            @Param("reqStart") LocalDateTime reqStart,
            @Param("reqEnd") LocalDateTime reqEnd);

    /**
     * Finds active/upcoming bookings for a slot today so the UI can show occupied time windows.
     */
    List<Booking> findBySlotIdAndStatusInAndScheduledStartBetweenOrderByScheduledStartAsc(
            Long slotId,
            Collection<BookingStatus> statuses,
            LocalDateTime startOfDay,
            LocalDateTime endOfDay);
}
