package com.sportmate.app.presentation.booking;

import com.sportmate.app.domain.model.CourtAvailability;
import com.sportmate.app.domain.model.CourtUnitSlots;
import com.sportmate.app.domain.model.Slot;
import com.sportmate.app.domain.model.SlotStatus;
import com.sportmate.app.domain.model.Sport;
import com.sportmate.app.testutil.ControllableCourtDiscoveryRepository;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/** Small slot grids for tests: "F" free, "B" booked, "U" unavailable, from 08:00 in 30-minute steps. */
final class SlotGridFixtures {
    static final Sport BADMINTON = new Sport("s-1", "Badminton", "badminton");

    private SlotGridFixtures() {
    }

    /** The venue every grid belongs to. */
    static final String VENUE_ID = "c-1";

    /** One court unit, named {@code "Court " + label}. */
    static CourtUnitSlots court(String label, String courtUnitId, String pattern, String... prices) {
        List<Slot> slots = new ArrayList<>();
        for (int i = 0; i < pattern.length(); i++) {
            int start = 8 * 60 + i * 30;
            SlotStatus status = pattern.charAt(i) == 'F' ? SlotStatus.FREE
                    : pattern.charAt(i) == 'B' ? SlotStatus.BOOKED : SlotStatus.UNAVAILABLE;
            BigDecimal price = new BigDecimal(i < prices.length ? prices[i] : "100000");
            slots.add(new Slot(time(start), time(start + 30), start * 60_000L, (start + 30) * 60_000L, status, price));
        }
        return new CourtUnitSlots(courtUnitId, "Court " + label, "VND", slots);
    }

    static CourtAvailability grid(String date, CourtUnitSlots... courts) {
        return new CourtAvailability(date, ControllableCourtDiscoveryRepository.court(VENUE_ID, "Venue A"),
                BADMINTON, 30, Arrays.asList(courts));
    }

    private static String time(int minutes) {
        return String.format(Locale.US, "%02d:%02d", minutes / 60, minutes % 60);
    }
}
