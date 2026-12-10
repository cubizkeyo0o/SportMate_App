package com.sportmate.app.presentation.booking;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.sportmate.app.domain.model.Weekday;

import org.junit.Test;

import java.util.TimeZone;

public class BookingTimesTest {
    private static final TimeZone HCM = TimeZone.getTimeZone("Asia/Ho_Chi_Minh");
    private static final long START_UTC = 4_094_852_400_000L; // 2099-10-05T03:00:00Z = 10:00 in Ho Chi Minh City

    @Test
    public void courtLocalTimeUsesTheCourtZoneNotThePhones() {
        TimeZone original = TimeZone.getDefault();
        try {
            TimeZone.setDefault(TimeZone.getTimeZone("America/Los_Angeles"));
            assertEquals(Long.valueOf(START_UTC), BookingTimes.toInstant("2099-10-05", "10:00", HCM));
        } finally {
            TimeZone.setDefault(original);
        }
    }

    @Test
    public void localTimeSkippedByDaylightSavingDoesNotExist() {
        TimeZone newYork = TimeZone.getTimeZone("America/New_York");
        // Clocks jump from 02:00 to 03:00 on 2026-03-08.
        assertNull(BookingTimes.toInstant("2026-03-08", "02:30", newYork));
        assertTrue(BookingTimes.toInstant("2026-03-08", "03:30", newYork) != null);
    }

    @Test
    public void weekdayOfPlainDates() {
        assertEquals(Weekday.MONDAY, BookingTimes.weekdayOf("2099-10-05"));
        assertEquals(Weekday.SUNDAY, BookingTimes.weekdayOf("2026-10-04"));
    }
}
