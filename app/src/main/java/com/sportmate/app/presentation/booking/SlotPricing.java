package com.sportmate.app.presentation.booking;

import androidx.annotation.NonNull;

import com.sportmate.app.domain.model.PricePeriod;
import com.sportmate.app.domain.model.Slot;
import com.sportmate.app.domain.model.Weekday;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Locale;

/**
 * The backend's pricing rule, for previews only: a booking is made of 30-minute slots, each slot
 * costs half the hourly price of the price period that contains it (or half the default price when
 * none does), and the total is rounded once to 2 decimals with halves away from zero. The backend
 * calculates the real total when the booking is created.
 */
final class SlotPricing {
    static final int SLOT_MINUTES = 30;
    private static final BigDecimal SLOTS_PER_HOUR = BigDecimal.valueOf(60 / SLOT_MINUTES);

    private SlotPricing() {
    }

    /** The total of slots from the availability grid, each carrying its hourly price. */
    @NonNull
    static BigDecimal total(@NonNull List<Slot> slots) {
        BigDecimal hourly = BigDecimal.ZERO;
        for (Slot slot : slots) {
            hourly = hourly.add(slot.getPricePerHour());
        }
        return round(hourly);
    }

    /**
     * The total of the court-local range [start, end) on one weekday. Times are {@code "HH:mm"} on
     * the hour or half hour, with start before end on the same day.
     */
    @NonNull
    static BigDecimal estimate(
            @NonNull BigDecimal defaultPricePerHour,
            @NonNull List<PricePeriod> periods,
            @NonNull Weekday day,
            @NonNull String start,
            @NonNull String end) {
        BigDecimal hourly = BigDecimal.ZERO;
        for (int minute = minutes(start); minute + SLOT_MINUTES <= minutes(end); minute += SLOT_MINUTES) {
            hourly = hourly.add(pricePerHourAt(defaultPricePerHour, periods, day,
                    time(minute), time(minute + SLOT_MINUTES)));
        }
        return round(hourly);
    }

    /** The hourly price of the slot [slotStart, slotEnd): its period's price, else the default. */
    @NonNull
    static BigDecimal pricePerHourAt(
            @NonNull BigDecimal defaultPricePerHour,
            @NonNull List<PricePeriod> periods,
            @NonNull Weekday day,
            @NonNull String slotStart,
            @NonNull String slotEnd) {
        for (PricePeriod period : periods) {
            // "HH:mm" strings compare correctly as text.
            if (period.getDay() == day && period.getStartsAt().compareTo(slotStart) <= 0
                    && period.getEndsAt().compareTo(slotEnd) >= 0) {
                return period.getPricePerHour();
            }
        }
        return defaultPricePerHour;
    }

    private static BigDecimal round(BigDecimal sumOfHourlyPrices) {
        // Prices are never negative, so HALF_UP is "away from zero".
        return sumOfHourlyPrices.divide(SLOTS_PER_HOUR, 2, RoundingMode.HALF_UP);
    }

    private static int minutes(String time) {
        return Integer.parseInt(time.substring(0, 2)) * 60 + Integer.parseInt(time.substring(3, 5));
    }

    private static String time(int minutes) {
        return String.format(Locale.US, "%02d:%02d", minutes / 60, minutes % 60);
    }
}
