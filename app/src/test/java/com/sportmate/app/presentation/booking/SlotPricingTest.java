package com.sportmate.app.presentation.booking;

import static org.junit.Assert.assertEquals;

import com.sportmate.app.domain.model.PricePeriod;
import com.sportmate.app.domain.model.Weekday;

import org.junit.Test;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/** The backend's per-slot pricing rule, used for previews. */
public class SlotPricingTest {
    private static final BigDecimal DEFAULT = new BigDecimal("100000");
    private static final List<PricePeriod> PERIODS = Arrays.asList(
            new PricePeriod(Weekday.TUESDAY, "17:00", "21:00", new BigDecimal("160000")),
            new PricePeriod(Weekday.SATURDAY, "06:00", "22:00", new BigDecimal("180000")));

    @Test
    public void withoutPeriodsEverySlotIsHalfTheDefaultPrice() {
        assertEquals(new BigDecimal("150000.00"),
                SlotPricing.estimate(DEFAULT, Collections.emptyList(), Weekday.MONDAY, "08:00", "09:30"));
    }

    @Test
    public void slotsInsideAPeriodUseItsPriceOnlyOnItsDay() {
        // 16:00-17:00 default, 17:00-19:00 at 160000.
        assertEquals(new BigDecimal("420000.00"),
                SlotPricing.estimate(DEFAULT, PERIODS, Weekday.TUESDAY, "16:00", "19:00"));
        // Same times on Monday: no period.
        assertEquals(new BigDecimal("300000.00"),
                SlotPricing.estimate(DEFAULT, PERIODS, Weekday.MONDAY, "16:00", "19:00"));
        // Half-hour edges: 20:30-21:00 in the period, 21:00-21:30 not.
        assertEquals(new BigDecimal("130000.00"),
                SlotPricing.estimate(DEFAULT, PERIODS, Weekday.TUESDAY, "20:30", "21:30"));
    }

    @Test
    public void totalIsRoundedOnceWithHalvesAwayFromZero() {
        // 0.25 per hour: each slot 0.125, two slots 0.25, three slots 0.375 -> 0.38.
        BigDecimal quarter = new BigDecimal("0.25");
        assertEquals(new BigDecimal("0.38"),
                SlotPricing.estimate(quarter, Collections.emptyList(), Weekday.MONDAY, "08:00", "09:30"));
        assertEquals(new BigDecimal("0.25"),
                SlotPricing.estimate(quarter, Collections.emptyList(), Weekday.MONDAY, "08:00", "09:00"));
    }

    @Test
    public void gridSlotsAreSummedTheSameWay() {
        assertEquals(new BigDecimal("140000.00"), SlotPricing.total(
                SlotGridFixtures.court("c-1", "cs-1", "FF", "100000", "180000").getSlots()));
        assertEquals(new BigDecimal("0.00"), SlotPricing.total(Collections.emptyList()));
    }
}
