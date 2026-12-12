package com.smartparking.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

/** Admin request to update Dynamic Pricing & Operational Rules in MySQL. */
public class PricingConfigRequest {

    @NotNull @Min(1)
    private Integer offPeakHourlyRate;

    @NotNull @Min(1)
    private Integer peakHourlyRate;

    @NotNull @Min(0)
    private Integer reservationBaseFee;

    @NotNull @Min(0) @Max(120)
    private Integer bufferMinutes;

    @NotNull @Min(0) @Max(240)
    private Integer freeCancelCutoffMinutes;

    @NotNull @Min(0) @Max(23)
    private Integer openingHour;

    @NotNull @Min(1) @Max(24)
    private Integer closingHour;

    @NotNull @Min(0) @Max(30)
    private Integer exitGraceMinutes;

    private boolean weekendPeakEnabled;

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
