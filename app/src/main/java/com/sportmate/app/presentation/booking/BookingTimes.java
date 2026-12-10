package com.sportmate.app.presentation.booking;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.sportmate.app.domain.model.Weekday;

import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;

/**
 * Court-local booking times. Wall-clock values of the court are converted to instants with the
 * court's IANA time zone, never the phone's.
 */
final class BookingTimes {
    private static final String DATE_PATTERN = "yyyy-MM-dd";
    private static final String DATE_TIME_PATTERN = "yyyy-MM-dd HH:mm";

    private BookingTimes() {
    }

    /**
     * The instant of a court-local date and time, or null if that local time does not exist in the
     * court's zone (skipped by a daylight-saving change).
     */
    @Nullable
    static Long toInstant(@NonNull String date, @NonNull String time, @NonNull TimeZone zone) {
        SimpleDateFormat format = format(DATE_TIME_PATTERN, zone);
        String local = date + " " + time;
        try {
            Date instant = format.parse(local);
            // A skipped local time parses to a different wall-clock time; reject it.
            return local.equals(format.format(instant)) ? instant.getTime() : null;
        } catch (ParseException e) {
            return null;
        }
    }

    /** The weekday of a calendar date (independent of any time zone). */
    @NonNull
    static Weekday weekdayOf(@NonNull String date) {
        Calendar calendar = Calendar.getInstance(TimeZone.getTimeZone("UTC"), Locale.US);
        try {
            calendar.setTime(format(DATE_PATTERN, TimeZone.getTimeZone("UTC")).parse(date));
        } catch (ParseException e) {
            throw new IllegalArgumentException("not a date", e);
        }
        // Calendar.SUNDAY is 1; Weekday is Sunday first like the backend.
        return Weekday.values()[calendar.get(Calendar.DAY_OF_WEEK) - Calendar.SUNDAY];
    }

    private static SimpleDateFormat format(String pattern, TimeZone zone) {
        SimpleDateFormat format = new SimpleDateFormat(pattern, Locale.US);
        format.setTimeZone(zone);
        format.setLenient(false);
        return format;
    }
}
