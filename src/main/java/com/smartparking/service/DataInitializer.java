package com.smartparking.service;

import com.smartparking.entity.ParkingSlot;
import com.smartparking.entity.PricingConfig;
import com.smartparking.entity.enums.SlotStatus;
import com.smartparking.entity.enums.VehicleCategory;
import com.smartparking.repository.ParkingSlotRepository;
import com.smartparking.repository.PricingConfigRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

/**
 * Seeds initial parking slots and default pricing rules into MySQL on first startup.
 * Safe for existing data: if records already exist in MySQL, nothing is overwritten.
 *
 * Slot Layout (20 Total Four-Wheeler Slots across 2 Floors):
 *   - Floor 1 (A101 - A103): 3 Advance Reservation slots (reservable = true)
 *   - Floor 1 (A104 - A110): 7 Walk-In slots (reservable = false)
 *   - Floor 2 (B101 - B103): 3 Advance Reservation slots (reservable = true)
 *   - Floor 2 (B104 - B110): 7 Walk-In slots (reservable = false)
 */
@Component
public class DataInitializer implements CommandLineRunner {

    private final ParkingSlotRepository slotRepository;
    private final PricingConfigRepository pricingConfigRepository;

    public DataInitializer(ParkingSlotRepository slotRepository,
                           PricingConfigRepository pricingConfigRepository) {
        this.slotRepository = slotRepository;
        this.pricingConfigRepository = pricingConfigRepository;
    }

    @Override
    @Transactional
    public void run(String... args) {
        seedDefaultPricingConfig();
        seedDefaultParkingSlots();
    }

    private void seedDefaultPricingConfig() {
        if (pricingConfigRepository.count() == 0) {
            PricingConfig config = new PricingConfig();
            config.setOffPeakHourlyRate(10);        // ₹10/hr Mon-Fri
            config.setPeakHourlyRate(20);           // ₹20/hr Sat & Sun
            config.setReservationBaseFee(50);       // ₹50 Advance Reservation fee
            config.setBufferMinutes(30);            // 30 min buffer before & after reservation
            config.setFreeCancelCutoffMinutes(60);  // Free cancellation >= 60 min before arrival
            config.setOpeningHour(8);               // 08:00 AM
            config.setClosingHour(22);              // 10:00 PM
            config.setExitGraceMinutes(5);          // 5 min grace before rounding up hour
            config.setWeekendPeakEnabled(true);
            pricingConfigRepository.save(config);
        }
    }

    private void seedDefaultParkingSlots() {
        if (slotRepository.count() > 0) {
            return; // Existing slots in MySQL are preserved
        }

        List<ParkingSlot> slots = new ArrayList<>();

        // Floor 1 (A101 - A110): A101-A103 Reservable, A104-A110 Walk-In
        for (int i = 101; i <= 110; i++) {
            boolean reservable = (i <= 103);
            slots.add(new ParkingSlot("A" + i, 1, VehicleCategory.FOUR_WHEELER, reservable, SlotStatus.AVAILABLE));
        }

        // Floor 2 (B101 - B110): B101-B103 Reservable, B104-B110 Walk-In
        for (int i = 101; i <= 110; i++) {
            boolean reservable = (i <= 103);
            slots.add(new ParkingSlot("B" + i, 2, VehicleCategory.FOUR_WHEELER, reservable, SlotStatus.AVAILABLE));
        }

        slotRepository.saveAll(slots);
    }
}
