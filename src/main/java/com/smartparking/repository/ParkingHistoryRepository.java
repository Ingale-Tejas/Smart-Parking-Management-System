package com.smartparking.repository;

import com.smartparking.entity.ParkingHistory;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;

/**
 * Repository for 'parking_history' table.
 * Queries strictly by recordDate so daily revenue and End-of-Day reports are accurate.
 */
public interface ParkingHistoryRepository extends JpaRepository<ParkingHistory, String> {

    List<ParkingHistory> findByRecordDateOrderByExitTimeAsc(LocalDate recordDate);

    List<ParkingHistory> findAllByOrderByExitTimeDesc();

    @Query("SELECT COALESCE(SUM(h.totalFee), 0) FROM ParkingHistory h WHERE h.recordDate = :recordDate")
    Integer sumRevenueByDate(@Param("recordDate") LocalDate recordDate);
}
