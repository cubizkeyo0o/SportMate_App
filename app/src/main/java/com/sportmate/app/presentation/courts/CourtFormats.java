package com.sportmate.app.presentation.courts;

import androidx.annotation.NonNull;
import androidx.annotation.StringRes;

import com.sportmate.app.R;
import com.sportmate.app.domain.model.Court;
import com.sportmate.app.domain.model.CourtUnit;
import com.sportmate.app.domain.model.CourtStatus;
import com.sportmate.app.domain.model.OperatingHour;
import com.sportmate.app.domain.model.PricePeriod;
import com.sportmate.app.domain.model.Sport;
import com.sportmate.app.domain.model.Weekday;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/** Display helpers for court screens (also used by booking and court management). */
public final class CourtFormats {
    private CourtFormats() {
    }

    /** One day of the week and its periods (empty when the court is closed that day). */
    static final class DayHours {
        final Weekday day;
        final List<OperatingHour> periods;

        DayHours(Weekday day, List<OperatingHour> periods) {
            this.day = day;
            this.periods = periods;
        }
    }

    /**
     * Groups periods under all seven days, Sunday first as in the backend. Periods keep their
     * backend order and values; nothing is merged or converted.
     */
    @NonNull
    static List<DayHours> byDay(@NonNull List<OperatingHour> hours) {
        Map<Weekday, List<OperatingHour>> grouped = new EnumMap<>(Weekday.class);
        for (Weekday day : Weekday.values()) {
            grouped.put(day, new ArrayList<>());
        }
        for (OperatingHour hour : hours) {
            grouped.get(hour.getDay()).add(hour);
        }
        List<DayHours> result = new ArrayList<>(grouped.size());
        for (Map.Entry<Weekday, List<OperatingHour>> entry : grouped.entrySet()) {
            result.add(new DayHours(entry.getKey(), Collections.unmodifiableList(entry.getValue())));
        }
        return Collections.unmodifiableList(result);
    }

    /**
     * The lowest and highest hourly price of a court unit: its default price and every price
     * period. Equal when the price never varies.
     */
    @NonNull
    static BigDecimal[] priceRange(@NonNull CourtUnit sport) {
        BigDecimal low = sport.getPricePerHour();
        BigDecimal high = low;
        for (PricePeriod period : sport.getPricePeriods()) {
            low = low.min(period.getPricePerHour());
            high = high.max(period.getPricePerHour());
        }
        return new BigDecimal[] {low, high};
    }

    /** The names of the sports of a venue's courts, joined by " · " (empty if it has none). */
    @NonNull
    static String sportNames(@NonNull Court court) {
        StringBuilder names = new StringBuilder();
        for (Sport sport : court.getSports()) {
            if (names.length() > 0) {
                names.append(" · ");
            }
            names.append(sport.getName());
        }
        return names.toString();
    }

    @StringRes
    public static int dayLabel(@NonNull Weekday day) {
        switch (day) {
            case SUNDAY:
                return R.string.day_sunday;
            case MONDAY:
                return R.string.day_monday;
            case TUESDAY:
                return R.string.day_tuesday;
            case WEDNESDAY:
                return R.string.day_wednesday;
            case THURSDAY:
                return R.string.day_thursday;
            case FRIDAY:
                return R.string.day_friday;
            case SATURDAY:
                return R.string.day_saturday;
            default:
                throw new IllegalArgumentException("unmapped day");
        }
    }

    @StringRes
    public static int statusLabel(@NonNull CourtStatus status) {
        switch (status) {
            case ACTIVE:
                return R.string.court_status_active;
            case INACTIVE:
                return R.string.court_status_inactive;
            default:
                return R.string.value_unknown;
        }
    }
}
