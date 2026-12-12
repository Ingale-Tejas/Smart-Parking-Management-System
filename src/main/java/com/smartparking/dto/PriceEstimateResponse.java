package com.smartparking.dto;

import com.smartparking.entity.enums.BookingType;

/**
 * Transparent pre-booking price calculation breakdown shown to the customer before booking.
 */
public class PriceEstimateResponse {

    private BookingType bookingType;
    private boolean weekendPeakDay;
    private String rateLabel;
    private Integer hourlyRate;
    private Integer reservationFee;
    private Integer durationHours;
    private Integer hourlyTotal;
    private Integer totalEstimatedAmount;
    private String calculationFormula;
    private String cancellationPolicy;

    public BookingType getBookingType() {
        return bookingType;
    }

    public void setBookingType(BookingType bookingType) {
        this.bookingType = bookingType;
    }

    public boolean isWeekendPeakDay() {
        return weekendPeakDay;
    }

    public void setWeekendPeakDay(boolean weekendPeakDay) {
        this.weekendPeakDay = weekendPeakDay;
    }

    public String getRateLabel() {
        return rateLabel;
    }

    public void setRateLabel(String rateLabel) {
        this.rateLabel = rateLabel;
    }

    public Integer getHourlyRate() {
        return hourlyRate;
    }

    public void setHourlyRate(Integer hourlyRate) {
        this.hourlyRate = hourlyRate;
    }

    public Integer getReservationFee() {
        return reservationFee;
    }

    public void setReservationFee(Integer reservationFee) {
        this.reservationFee = reservationFee;
    }

    public Integer getDurationHours() {
        return durationHours;
    }

    public void setDurationHours(Integer durationHours) {
        this.durationHours = durationHours;
    }

    public Integer getHourlyTotal() {
        return hourlyTotal;
    }

    public void setHourlyTotal(Integer hourlyTotal) {
        this.hourlyTotal = hourlyTotal;
    }

    public Integer getTotalEstimatedAmount() {
        return totalEstimatedAmount;
    }

    public void setTotalEstimatedAmount(Integer totalEstimatedAmount) {
        this.totalEstimatedAmount = totalEstimatedAmount;
    }

    public String getCalculationFormula() {
        return calculationFormula;
    }

    public void setCalculationFormula(String calculationFormula) {
        this.calculationFormula = calculationFormula;
    }

    public String getCancellationPolicy() {
        return cancellationPolicy;
    }

    public void setCancellationPolicy(String cancellationPolicy) {
        this.cancellationPolicy = cancellationPolicy;
    }
}
