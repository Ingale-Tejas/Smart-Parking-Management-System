package com.smartparking.entity;

import jakarta.persistence.*;

/**
 * Dynamic pricing and parking rule configuration stored in MySQL ('pricing_config' table).
 * Storing rules in MySQL instead of hardcoding in Java means the Admin can update rates,
 * grace periods, or operating hours directly from the Admin Dashboard without restarting!
 */
@Entity
@Table(name = "pricing_config")
public class PricingConfig {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Weekday (Monday-Friday) parking rate per hour in INR (default: ₹10) */
    @Column(name = "off_peak_hourly_rate", nullable = false)
    private Integer offPeakHourlyRate = 10;

    /** Weekend (Saturday & Sunday) peak parking rate per hour in INR (default: ₹20) */
    @Column(name = "peak_hourly_rate", nullable = false)
    private Integer peakHourlyRate = 20;

    /** Upfront booking fee charged for Advance Reservations in INR (default: ₹50) */
    @Column(name = "reservation_base_fee", nullable = false)
    private Integer reservationBaseFee = 50;

    /** Turnaround buffer before and after each advance reservation in minutes (default: 30) */
    @Column(name = "buffer_minutes", nullable = false)
    private Integer bufferMinutes = 30;

    /** Free cancellation cutoff in minutes before arrival (default: 60 min = 1 hour) */
    @Column(name = "free_cancel_cutoff_minutes", nullable = false)
    private Integer freeCancelCutoffMinutes = 60;

    /** Mall parking opening hour in 24h format (default: 8 -> 08:00 AM) */
    @Column(name = "opening_hour", nullable = false)
    private Integer openingHour = 8;

    /** Mall parking closing hour in 24h format (default: 22 -> 10:00 PM) */
    @Column(name = "closing_hour", nullable = false)
    private Integer closingHour = 22;

    /**
     * Small grace window at exit before charging the next full hour (default: 5 min).
     * Example: 1 hr 04 min counts as 1 hr; 1 hr 20 min rounds up to 2 hrs.
     */
    @Column(name = "exit_grace_minutes", nullable = false)
    private Integer exitGraceMinutes = 5;

    /** Whether Saturday & Sunday count as Peak Rate (₹20/hr) all day */
    @Column(name = "weekend_peak_enabled", nullable = false)
    private boolean weekendPeakEnabled = true;

    public PricingConfig() {
    }

    // --- Getters and Setters ---

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Integer getOffPeakHourlyRate() {
        return offPeakHourlyRate;
    }

    public void setOffPeakHourlyRate(Integer offPeakHourlyRate) {
        this.offPeakHourlyRate = offPeakHourlyRate;
    }

    public Integer getPeakHourlyRate() {
        return peakHourlyRate;
    }

    public void setPeakHourlyRate(Integer peakHourlyRate) {
        this.peakHourlyRate = peakHourlyRate;
    }

    public Integer getReservationBaseFee() {
        return reservationBaseFee;
    }

    public void setReservationBaseFee(Integer reservationBaseFee) {
        this.reservationBaseFee = reservationBaseFee;
    }

    public Integer getBufferMinutes() {
        return bufferMinutes;
    }

    public void setBufferMinutes(Integer bufferMinutes) {
        this.bufferMinutes = bufferMinutes;
    }

    public Integer getFreeCancelCutoffMinutes() {
        return freeCancelCutoffMinutes;
    }

    public void setFreeCancelCutoffMinutes(Integer freeCancelCutoffMinutes) {
        this.freeCancelCutoffMinutes = freeCancelCutoffMinutes;
    }

    public Integer getOpeningHour() {
        return openingHour;
    }

    public void setOpeningHour(Integer openingHour) {
        this.openingHour = openingHour;
    }

    public Integer getClosingHour() {
        return closingHour;
    }

    public void setClosingHour(Integer closingHour) {
        this.closingHour = closingHour;
    }

    public Integer getExitGraceMinutes() {
        return exitGraceMinutes;
    }

    public void setExitGraceMinutes(Integer exitGraceMinutes) {
        this.exitGraceMinutes = exitGraceMinutes;
    }

    public boolean isWeekendPeakEnabled() {
        return weekendPeakEnabled;
    }

    public void setWeekendPeakEnabled(boolean weekendPeakEnabled) {
        this.weekendPeakEnabled = weekendPeakEnabled;
    }
}
