package com.sportmate.app.presentation.booking;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import com.sportmate.app.domain.model.CourtUnitSlots;

import org.junit.Test;

/** Selecting consecutive free slots of one court. */
public class SlotSelectionTest {
    //                                                       index: 0123456
    private static final CourtUnitSlots A = SlotGridFixtures.court("a", "cs-a", "FFFBFFU");
    private static final CourtUnitSlots B = SlotGridFixtures.court("b", "cs-b", "FFFFFFF");

    @Test
    public void firstTapSelectsOneFreeSlot() {
        assertRange(SlotSelection.tap(null, A, 1), "cs-a", 1, 1);
    }

    @Test
    public void takenSlotsCannotBeSelected() {
        assertNull(SlotSelection.tap(null, A, 3));
        assertNull(SlotSelection.tap(null, A, 6));
        SlotSelection current = new SlotSelection("cs-a", 0, 1);
        assertSame(current, SlotSelection.tap(current, A, 3));
        assertSame(current, SlotSelection.tap(current, A, 99));
    }

    @Test
    public void tappingFurtherOnTheSameCourtExtendsTheRange() {
        SlotSelection selection = SlotSelection.tap(null, A, 0);
        selection = SlotSelection.tap(selection, A, 2);
        assertRange(selection, "cs-a", 0, 2);
        // And backwards.
        assertRange(SlotSelection.tap(new SlotSelection("cs-a", 2, 2), A, 0), "cs-a", 0, 2);
    }

    @Test
    public void aRangeNeverCrossesATakenSlot() {
        // 3 is booked: tapping 4 starts again from 4.
        assertRange(SlotSelection.tap(new SlotSelection("cs-a", 0, 2), A, 4), "cs-a", 4, 4);
    }

    @Test
    public void anotherCourtStartsAgain() {
        assertRange(SlotSelection.tap(new SlotSelection("cs-a", 0, 2), B, 5), "cs-b", 5, 5);
    }

    @Test
    public void tappingEndsShrinksAndTheMiddleKeepsOnlyThatSlot() {
        SlotSelection range = new SlotSelection("cs-b", 1, 4);
        assertRange(SlotSelection.tap(range, B, 1), "cs-b", 2, 4);
        assertRange(SlotSelection.tap(range, B, 4), "cs-b", 1, 3);
        assertRange(SlotSelection.tap(range, B, 2), "cs-b", 2, 2);
        assertNull(SlotSelection.tap(new SlotSelection("cs-b", 3, 3), B, 3));
    }

    @Test
    public void slotsOfReturnsNothingOnceASlotIsTaken() {
        SlotSelection selection = new SlotSelection("cs-a", 0, 2);
        assertEquals(3, selection.slotsOf(A).size());
        // The same indices after a refresh where slot 1 was booked meanwhile.
        assertTrue(selection.slotsOf(SlotGridFixtures.court("a", "cs-a", "FBF")).isEmpty());
        assertTrue(selection.slotsOf(B).isEmpty());
    }

    @Test
    public void ofTimesFindsTheSameTimesWhenEverySlotIsFree() {
        // Slots start at 08:00 and last 30 minutes.
        assertRange(SlotSelection.ofTimes(B, "09:00", "10:30"), "cs-b", 2, 4);
        assertRange(SlotSelection.ofTimes(A, "08:00", "08:30"), "cs-a", 0, 0);
    }

    @Test
    public void ofTimesIsNullWhenASlotIsTakenOrTheTimesAreNotOnTheGrid() {
        assertNull(SlotSelection.ofTimes(A, "09:00", "10:00"));
        assertNull(SlotSelection.ofTimes(A, "07:00", "08:30"));
        assertNull(SlotSelection.ofTimes(B, "11:00", "12:00"));
    }

    private static void assertRange(SlotSelection selection, String courtUnitId, int from, int to) {
        assertEquals(courtUnitId, selection.courtUnitId);
        assertEquals(from, selection.from);
        assertEquals(to, selection.to);
    }
}
