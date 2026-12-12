package com.smartparking.repository;

import com.smartparking.entity.ParkingSlot;
import com.smartparking.entity.enums.SlotStatus;
import com.smartparking.entity.enums.VehicleCategory;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

/**
 * Spring Data JPA Repository for 'parking_slots' table.
 * Includes PESSIMISTIC_WRITE lock methods (SELECT ... FOR UPDATE in MySQL)
 * to prevent two concurrent requests from allocating or booking the same slot.
 */
public interface ParkingSlotRepository extends JpaRepository<ParkingSlot, Long> {

    List<ParkingSlot> findAllByOrderByFloorNumberAscSlotNumberAsc();

    Optional<ParkingSlot> findBySlotNumberIgnoreCase(String slotNumber);

    boolean existsBySlotNumberIgnoreCase(String slotNumber);

    /**
     * Locks and returns a single slot row by slotNumber for concurrent reservation checks.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT s FROM ParkingSlot s WHERE UPPER(s.slotNumber) = UPPER(:slotNumber)")
    Optional<ParkingSlot> findBySlotNumberForUpdate(@Param("slotNumber") String slotNumber);

    /**
     * Locks and returns all walk-in slots (reservable = false) that are currently AVAILABLE,
     * ordered by floorNumber and slotNumber so the nearest slot (e.g. A101 or B206) is assigned first.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT s FROM ParkingSlot s " +
           "WHERE s.vehicleCategory = :category " +
           "AND s.reservable = false " +
           "AND s.status = :status " +
           "ORDER BY s.floorNumber ASC, s.slotNumber ASC")
    List<ParkingSlot> findAvailableWalkInSlotsForUpdate(
            @Param("category") VehicleCategory category,
            @Param("status") SlotStatus status);

    /**
     * Locks and returns all dedicated Advance Reservation slots (reservable = true)
     * that are not in MAINTENANCE, ordered by slotNumber.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT s FROM ParkingSlot s " +
           "WHERE s.vehicleCategory = :category " +
           "AND s.reservable = true " +
           "AND s.status <> com.smartparking.entity.enums.SlotStatus.MAINTENANCE " +
           "ORDER BY s.floorNumber ASC, s.slotNumber ASC")
    List<ParkingSlot> findActiveReservableSlotsForUpdate(@Param("category") VehicleCategory category);

    /**
     * Non-locking read of reservable slots (used for read-only availability display).
     */
    List<ParkingSlot> findByVehicleCategoryAndReservableTrueOrderByFloorNumberAscSlotNumberAsc(VehicleCategory category);
}
