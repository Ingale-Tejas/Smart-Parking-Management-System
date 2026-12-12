package com.smartparking.service;

import com.smartparking.dto.PriceEstimateResponse;
import com.smartparking.dto.PricingConfigRequest;
import com.smartparking.entity.Booking;
import com.smartparking.entity.PricingConfig;
import com.smartparking.entity.enums.BookingType;
import com.smartparking.exception.BadRequestException;
import com.smartparking.repository.PricingConfigRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.DayOfWeek;
import java.time.Duration;
import java.time.LocalDateTime;

/**
 * Dynamic Pricing Engine reading all rates and rules from MySQL ('pricing_config').
 *
 * Pricing Rules:
 *   - Weekday (Mon-Fri): ₹10 / hour
 *   - Weekend Peak (Sat & Sun, whole operating day 08:00-22:00): ₹20 / hour
 *   - Walk-In: billableHours * hourlyRate (minimum 1 hour)
 *   - Advance Reservation: ₹50 base reservation fee + (bookedHours * hourlyRate)
 *   - Partial Hour Rounding: rounds UP to next full hour (with 5-min exit grace)
 */
@Service
public class PricingService {

    private final PricingConfigRepository pricingConfigRepository;

    public PricingService(PricingConfigRepository pricingConfigRepository) {
        this.pricingConfigRepository = pricingConfigRepository;
    }

    /**
     * Loads the active PricingConfig row from MySQL (creates default if table is empty).
     * Synchronized to avoid duplicate default rows if scheduler & initializer race on first boot.
     */
    public synchronized PricingConfig getActiveConfig() {
        return pricingConfigRepository.findAll().stream()
                .findFirst()
                .orElseGet(() -> pricingConfigRepository.save(new PricingConfig()));
    }

    /**
     * Allows Admin to update rates, buffer, grace period, or operating hours in MySQL.
     */
    @Transactional
    public PricingConfig updateConfig(PricingConfigRequest req) {
        if (req.getClosingHour() <= req.getOpeningHour()) {
            throw new BadRequestException("Closing hour must be greater than opening hour.");
        }
        PricingConfig config = getActiveConfig();
        config.setOffPeakHourlyRate(req.getOffPeakHourlyRate());
        config.setPeakHourlyRate(req.getPeakHourlyRate());
        config.setReservationBaseFee(req.getReservationBaseFee());
        config.setBufferMinutes(req.getBufferMinutes());
        config.setFreeCancelCutoffMinutes(req.getFreeCancelCutoffMinutes());
        config.setOpeningHour(req.getOpeningHour());
        config.setClosingHour(req.getClosingHour());
        config.setExitGraceMinutes(req.getExitGraceMinutes());
        config.setWeekendPeakEnabled(req.isWeekendPeakEnabled());
        return pricingConfigRepository.save(config);
    }

    /**
     * Determines whether the given date/time falls on a Weekend Peak Day (Sat/Sun).
     */
    public boolean isPeakDay(LocalDateTime dateTime, PricingConfig config) {
        if (!config.isWeekendPeakEnabled()) {
            return false;
        }
        DayOfWeek day = dateTime.getDayOfWeek();
        return day == DayOfWeek.SATURDAY || day == DayOfWeek.SUNDAY;
    }

    /**
     * Returns ₹20/hr on Saturday/Sunday (when weekend peak is enabled), else ₹10/hr.
     */
    public int getApplicableHourlyRate(LocalDateTime dateTime, PricingConfig config) {
        return isPeakDay(dateTime, config)
                ? config.getPeakHourlyRate()
                : config.getOffPeakHourlyRate();
    }

    /**
     * Calculates transparent pre-booking charge estimate to display before the customer confirms.
     */
    public PriceEstimateResponse calculateEstimate(BookingType bookingType,
                                                   LocalDateTime targetTime,
                                                   int durationHours) {
        if (durationHours < 1) {
            throw new BadRequestException("Duration must be at least 1 hour.");
        }

        PricingConfig config = getActiveConfig();
        boolean weekendPeak = isPeakDay(targetTime, config);
        int hourlyRate = getApplicableHourlyRate(targetTime, config);
        int reservationFee = (bookingType == BookingType.ADVANCE) ? config.getReservationBaseFee() : 0;
        int hourlyTotal = durationHours * hourlyRate;
        int total = reservationFee + hourlyTotal;

        String rateLabel = weekendPeak
                ? "Weekend Peak Rate (Sat/Sun)"
                : "Weekday Off-Peak Rate (Mon-Fri)";

        String formula = (bookingType == BookingType.ADVANCE)
                ? String.format("₹%d (Reservation Fee) + (%d hr%s × ₹%d/hr) = ₹%d",
                        reservationFee, durationHours, durationHours > 1 ? "s" : "", hourlyRate, total)
                : String.format("%d hr%s × ₹%d/hr = ₹%d",
                        durationHours, durationHours > 1 ? "s" : "", hourlyRate, total);

        PriceEstimateResponse response = new PriceEstimateResponse();
        response.setBookingType(bookingType);
        response.setWeekendPeakDay(weekendPeak);
        response.setRateLabel(rateLabel);
        response.setHourlyRate(hourlyRate);
        response.setReservationFee(reservationFee);
        response.setDurationHours(durationHours);
        response.setHourlyTotal(hourlyTotal);
        response.setTotalEstimatedAmount(total);
        response.setCalculationFormula(formula);
        response.setCancellationPolicy(String.format(
                "Free cancellation (100%% refund) up to %d minutes before arrival. Cancellations within %d minutes forfeit the fee.",
                config.getFreeCancelCutoffMinutes(), config.getFreeCancelCutoffMinutes()));
        return response;
    }

    /**
     * Rounds parking duration UP to the next full hour (minimum 1 hour),
     * applying the configured exit grace window (default 5 minutes).
     * Example: 1 hr 04 min -> 1 hr; 1 hr 20 min -> 2 hrs.
     */
    public int calculateBillableHours(LocalDateTime entryTime, LocalDateTime exitTime, PricingConfig config) {
        long totalMinutes = Math.max(1, Duration.between(entryTime, exitTime).toMinutes());
        if (totalMinutes <= 60) {
            return 1;
        }
        long adjustedMinutes = Math.max(1, totalMinutes - config.getExitGraceMinutes());
        return (int) Math.max(1, (adjustedMinutes + 59) / 60);
    }

    /**
     * Computes final fee at vehicle exit, handling both Walk-In and Advance Reservations
     * (including any overstay hours beyond the booked duration).
     */
    public int calculateFinalExitFee(Booking booking, LocalDateTime exitTime, PricingConfig config) {
        LocalDateTime billingStart = booking.getActualEntryTime() != null
                ? booking.getActualEntryTime()
                : booking.getScheduledStart();

        int actualHours = calculateBillableHours(billingStart, exitTime, config);

        if (booking.getBookingType() == BookingType.ADVANCE) {
            int booked = booking.getBookedHours() != null ? booking.getBookedHours() : 1;
            int billableHours = Math.max(booked, actualHours);
            return booking.getReservationFee() + (billableHours * booking.getHourlyRate());
        }

        // Walk-in: purely hourly rate * rounded-up hours
        return actualHours * booking.getHourlyRate();
    }
}
