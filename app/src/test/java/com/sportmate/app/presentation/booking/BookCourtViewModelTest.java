package com.sportmate.app.presentation.booking;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;
import androidx.lifecycle.SavedStateHandle;

import com.sportmate.app.domain.common.AppError;
import com.sportmate.app.domain.model.CourtUnit;
import com.sportmate.app.domain.model.CourtUnitSlots;
import com.sportmate.app.domain.model.Sport;
import com.sportmate.app.presentation.common.Event;
import com.sportmate.app.presentation.common.UiState;
import com.sportmate.app.testutil.ControllableCourtDiscoveryRepository;

import org.junit.Rule;
import org.junit.Test;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.Calendar;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TimeZone;

public class BookCourtViewModelTest {
    private static final Sport BADMINTON = new Sport("s-1", "Badminton", "badminton");
    private static final Sport TENNIS = new Sport("s-2", "Tennis", "tennis");

    @Rule
    public InstantTaskExecutorRule instantTaskExecutorRule = new InstantTaskExecutorRule();

    private final ControllableCourtDiscoveryRepository courts = new ControllableCourtDiscoveryRepository();

    @Test
    public void loadsTheVenuesDistinctSportsAndTheFirstSportsGridForToday() {
        BookCourtViewModel viewModel = viewModel(null);
        assertEquals(1, courts.sportsCalls);
        assertEquals(SlotGridFixtures.VENUE_ID, courts.lastCourtId);
        assertEquals(UiState.Status.LOADING, viewModel.getSports().getValue().getStatus());

        loadUnits();

        assertEquals(Arrays.asList(BADMINTON, TENNIS), viewModel.getSports().getValue().getData());
        assertEquals("s-1", viewModel.getSportId().getValue());
        assertEquals(viewModel.getDates().get(0), viewModel.getDate().getValue());
        assertEquals(SlotGridFixtures.VENUE_ID, courts.lastCourtId);
        assertEquals("s-1", courts.lastSportId);
        assertEquals(viewModel.getDates().get(0), courts.lastDate);
        assertEquals(UiState.Status.LOADING, viewModel.getAvailability().getValue().getStatus());
    }

    @Test
    public void theSportArgumentIsPreselectedWhenTheVenueHasIt() {
        BookCourtViewModel viewModel = viewModel("s-2");
        loadUnits();

        assertEquals("s-2", viewModel.getSportId().getValue());
        assertEquals("s-2", courts.lastSportId);
    }

    @Test
    public void aSportArgumentTheVenueLacksFallsBackToItsFirstSport() {
        BookCourtViewModel viewModel = viewModel("s-9");
        loadUnits();

        assertEquals("s-1", viewModel.getSportId().getValue());
    }

    @Test
    public void everyCourtUnitOfTheSportIsARow() {
        BookCourtViewModel viewModel = loadedGrid();

        assertEquals(2, viewModel.getAvailability().getValue().getData().getUnits().size());
        assertEquals("Court a", viewModel.getAvailability().getValue().getData().getUnits().get(0).getName());
    }

    @Test(expected = IllegalArgumentException.class)
    public void theVenueArgumentIsRequired() {
        new BookCourtViewModel(courts, new SavedStateHandle(new HashMap<>()));
    }

    @Test
    public void choicesOnSeveralDaysAreKeptTogether() {
        BookCourtViewModel viewModel = loadedGrid();
        String today = viewModel.getDates().get(0);
        String later = viewModel.getDates().get(3);
        viewModel.tapSlot("cs-a", 0);
        viewModel.tapSlot("cs-a", 1);

        viewModel.selectDate(later);
        assertEquals(2, courts.availabilityCalls);
        assertEquals(later, courts.lastDate);
        courts.availabilityCallback.onSuccess(SlotGridFixtures.grid(later,
                SlotGridFixtures.court("a", "cs-a", "FFFF"),
                SlotGridFixtures.court("b", "cs-b", "FFFF")));
        // The other day's choice is kept but not shown on this day's grid.
        assertTrue(viewModel.getSelections().getValue().isEmpty());
        assertEquals(1, viewModel.getChoices().getValue().size());

        viewModel.tapSlot("cs-b", 2);

        List<BookCourtViewModel.Choice> choices = viewModel.getChoices().getValue();
        assertEquals(2, choices.size());
        assertChoice(choices.get(0), today, "cs-a", "08:00", "09:00");
        assertChoice(choices.get(1), later, "cs-b", "09:00", "09:30");
        assertEquals(new java.util.HashSet<>(Arrays.asList(today, later)), viewModel.getChosenDates());

        // Back on the first day, its choice is shown again.
        viewModel.selectDate(today);
        courts.availabilityCallback.onSuccess(SlotGridFixtures.grid(today,
                SlotGridFixtures.court("a", "cs-a", "FFFB"),
                SlotGridFixtures.court("b", "cs-b", "FFFF")));
        List<SlotSelection> shown = viewModel.getSelections().getValue();
        assertEquals(1, shown.size());
        assertEquals("cs-a", shown.get(0).courtUnitId);
        assertEquals(0, shown.get(0).from);
        assertEquals(1, shown.get(0).to);
        assertEquals(2, viewModel.getChoices().getValue().size());
        assertNull(viewModel.getChoicesRemoved().getValue());
    }

    @Test
    public void aReloadedGridDropsChoicesThatAreNoLongerFree() {
        BookCourtViewModel viewModel = loadedGrid();
        viewModel.tapSlot("cs-a", 1);
        viewModel.tapSlot("cs-b", 0);

        viewModel.refresh();
        courts.availabilityCallback.onSuccess(SlotGridFixtures.grid("2099-10-05",
                SlotGridFixtures.court("a", "cs-a", "FBFB"),
                SlotGridFixtures.court("b", "cs-b", "FFFF")));

        List<BookCourtViewModel.Choice> removed = viewModel.getChoicesRemoved().getValue().getContentIfNotHandled();
        assertEquals(1, removed.size());
        assertEquals("cs-a", removed.get(0).unit.getCourtUnitId());
        List<BookCourtViewModel.Choice> choices = viewModel.getChoices().getValue();
        assertEquals(1, choices.size());
        assertEquals("cs-b", choices.get(0).unit.getCourtUnitId());
    }

    @Test
    public void severalCourtsAndTimesCanBeChosenOnOneDay() {
        BookCourtViewModel viewModel = loadedGrid();

        viewModel.tapSlot("cs-a", 0);
        viewModel.tapSlot("cs-b", 0);
        // Extends the last tapped choice, on court b.
        viewModel.tapSlot("cs-b", 2);
        // Court a is not the last tapped court: a new choice.
        viewModel.tapSlot("cs-a", 2);

        List<BookCourtViewModel.Choice> choices = viewModel.getChoices().getValue();
        assertEquals(3, choices.size());
        assertChoice(choices.get(0), "2099-10-05", "cs-a", "08:00", "08:30");
        assertChoice(choices.get(1), "2099-10-05", "cs-b", "08:00", "09:30");
        assertChoice(choices.get(2), "2099-10-05", "cs-a", "09:00", "09:30");
        assertEquals(3, viewModel.getSelections().getValue().size());
        // 50000 + 3 x 50000 + 80000.
        assertEquals(new BigDecimal("280000.00"), BookCourtViewModel.total(choices));
    }

    @Test
    public void tappingAChosenSlotShrinksOrRemovesItsChoice() {
        BookCourtViewModel viewModel = loadedGrid();
        viewModel.tapSlot("cs-b", 0);
        viewModel.tapSlot("cs-b", 2);

        viewModel.tapSlot("cs-b", 0);
        assertChoice(viewModel.getChoices().getValue().get(0), "2099-10-05", "cs-b", "08:30", "09:30");
        viewModel.tapSlot("cs-b", 1);
        assertChoice(viewModel.getChoices().getValue().get(0), "2099-10-05", "cs-b", "09:00", "09:30");
        viewModel.tapSlot("cs-b", 2);
        assertTrue(viewModel.getChoices().getValue().isEmpty());
    }

    @Test
    public void aChoiceNeverGrowsOverATakenOrChosenSlot() {
        BookCourtViewModel viewModel = loadedGrid();
        // Slot 3 of court a is booked.
        viewModel.tapSlot("cs-a", 3);
        assertTrue(viewModel.getChoices().getValue().isEmpty());

        viewModel.tapSlot("cs-b", 1);
        viewModel.tapSlot("cs-a", 0);
        viewModel.tapSlot("cs-b", 3);
        // Growing 3 back to 0 would cover the choice at 1: a new choice starts at 0.
        viewModel.tapSlot("cs-b", 0);

        List<BookCourtViewModel.Choice> choices = viewModel.getChoices().getValue();
        assertEquals(4, choices.size());
        assertChoice(choices.get(1), "2099-10-05", "cs-b", "08:00", "08:30");
        assertChoice(choices.get(2), "2099-10-05", "cs-b", "08:30", "09:00");
        assertChoice(choices.get(3), "2099-10-05", "cs-b", "09:30", "10:00");
    }

    @Test
    public void atMostTwentyChoicesCanBeMade() {
        BookCourtViewModel viewModel = viewModel(null, "2099-10-05");
        loadUnits();
        CourtUnitSlots[] many = new CourtUnitSlots[BookCourtViewModel.MAX_CHOICES + 1];
        for (int i = 0; i < many.length; i++) {
            many[i] = SlotGridFixtures.court("u" + i, "cs-" + i, "FF");
        }
        courts.availabilityCallback.onSuccess(SlotGridFixtures.grid("2099-10-05", many));

        for (int i = 0; i < many.length; i++) {
            viewModel.tapSlot("cs-" + i, 0);
        }

        assertEquals(BookCourtViewModel.MAX_CHOICES, viewModel.getChoices().getValue().size());
        assertTrue(viewModel.getLimitReached().getValue().getContentIfNotHandled());
    }

    @Test
    public void changingTheSportKeepsTheChoices() {
        BookCourtViewModel viewModel = loadedGrid();
        viewModel.tapSlot("cs-a", 0);

        viewModel.selectSport("s-2");
        assertEquals(2, courts.availabilityCalls);
        assertEquals("s-2", courts.lastSportId);
        courts.availabilityCallback.onSuccess(SlotGridFixtures.grid("2099-10-05",
                SlotGridFixtures.court("t", "cs-t", "FFFF")));
        assertTrue(viewModel.getSelections().getValue().isEmpty());
        assertEquals(1, viewModel.getChoices().getValue().size());
        assertNull(viewModel.getChoicesRemoved().getValue());

        // Choosing what is already chosen, or a day outside the strip, does nothing.
        viewModel.selectSport("s-2");
        viewModel.selectDate("1999-01-01");
        assertEquals(2, courts.availabilityCalls);
    }

    @Test
    public void selectedSlotsGiveTheChoiceAndItsTotal() {
        BookCourtViewModel viewModel = loadedGrid();

        viewModel.tapSlot("cs-a", 0);
        viewModel.tapSlot("cs-a", 2);

        BookCourtViewModel.Choice choice = viewModel.getChoices().getValue().get(0);
        assertEquals("cs-a", choice.unit.getCourtUnitId());
        assertEquals("08:00", choice.startTime());
        assertEquals("09:30", choice.endTime());
        // 100000/h, 100000/h, 160000/h: 50000 + 50000 + 80000.
        assertEquals(new BigDecimal("180000.00"), choice.total);

        viewModel.clearSelection();
        assertTrue(viewModel.getChoices().getValue().isEmpty());
        assertTrue(viewModel.getSelections().getValue().isEmpty());
    }

    @Test
    public void continuingPassesEveryChoiceOnce() {
        BookCourtViewModel viewModel = loadedGrid();
        viewModel.continueToSummary();
        assertNull(viewModel.getShowSummary().getValue());

        viewModel.tapSlot("cs-b", 1);
        viewModel.tapSlot("cs-a", 0);
        viewModel.continueToSummary();

        Event<List<BookCourtViewModel.Choice>> event = viewModel.getShowSummary().getValue();
        List<BookCourtViewModel.Choice> choices = event.getContentIfNotHandled();
        assertEquals(2, choices.size());
        assertChoice(choices.get(0), "2099-10-05", "cs-a", "08:00", "08:30");
        assertChoice(choices.get(1), "2099-10-05", "cs-b", "08:30", "09:00");
        assertEquals("Court b", choices.get(1).unit.getName());
        assertNull(event.getContentIfNotHandled());
    }

    @Test
    public void anOutdatedGridResponseIsIgnored() {
        BookCourtViewModel viewModel = viewModel(null);
        loadUnits();
        com.sportmate.app.domain.common.ResultCallback<com.sportmate.app.domain.model.CourtAvailability> first =
                courts.availabilityCallback;
        viewModel.selectSport("s-2");

        first.onSuccess(SlotGridFixtures.grid("2099-10-05", SlotGridFixtures.court("a", "cs-a", "FF")));

        assertEquals(UiState.Status.LOADING, viewModel.getAvailability().getValue().getStatus());
    }

    @Test
    public void failuresAreRetried() {
        BookCourtViewModel viewModel = viewModel(null);
        courts.sportsCallback.onError(AppError.of(AppError.Kind.NETWORK));
        assertEquals(UiState.Status.ERROR, viewModel.getSports().getValue().getStatus());

        viewModel.retry();
        assertEquals(2, courts.sportsCalls);

        loadUnits();
        courts.availabilityCallback.onError(AppError.of(AppError.Kind.NETWORK));
        assertEquals(UiState.Status.ERROR, viewModel.getAvailability().getValue().getStatus());

        viewModel.retry();
        assertEquals(2, courts.availabilityCalls);
        assertEquals(2, courts.sportsCalls);
    }

    @Test
    public void refreshReloadsTheSameSportAndDay() {
        BookCourtViewModel viewModel = loadedGrid();

        viewModel.refresh();

        assertEquals(2, courts.availabilityCalls);
        assertEquals("s-1", courts.lastSportId);
    }

    @Test
    public void theDateStripStartsTodayAndRunsTwoWeeks() {
        TimeZone original = TimeZone.getDefault();
        try {
            TimeZone.setDefault(TimeZone.getTimeZone("UTC"));
            Calendar calendar = Calendar.getInstance();
            calendar.clear();
            calendar.set(2099, Calendar.DECEMBER, 25, 23, 0);
            List<String> days = BookCourtViewModel.nextDays(calendar.getTimeInMillis());

            assertEquals(BookCourtViewModel.DAYS_SHOWN, days.size());
            assertEquals("2099-12-25", days.get(0));
            assertEquals("2100-01-07", days.get(13));
        } finally {
            TimeZone.setDefault(original);
        }
    }

    @Test
    public void onClearedCancelsPendingLoads() {
        BookCourtViewModel viewModel = viewModel(null);
        loadUnits();

        viewModel.onCleared();

        // The court units load and the grid load.
        assertEquals(2, courts.cancelled);
    }

    private static void assertChoice(BookCourtViewModel.Choice choice, String date, String courtUnitId,
            String start, String end) {
        assertEquals(date, choice.date);
        assertEquals(courtUnitId, choice.unit.getCourtUnitId());
        assertEquals(start, choice.startTime());
        assertEquals(end, choice.endTime());
    }

    private BookCourtViewModel loadedGrid() {
        BookCourtViewModel viewModel = viewModel(null, "2099-10-05");
        loadUnits();
        courts.availabilityCallback.onSuccess(SlotGridFixtures.grid("2099-10-05",
                SlotGridFixtures.court("a", "cs-a", "FFFB", "100000", "100000", "160000"),
                SlotGridFixtures.court("b", "cs-b", "FFFF")));
        return viewModel;
    }

    /** Two badminton courts and one tennis court. */
    private void loadUnits() {
        courts.sportsCallback.onSuccess(Arrays.asList(
                new CourtUnit("cs-a", "Court a", BADMINTON, new BigDecimal("100000"), "VND"),
                new CourtUnit("cs-b", "Court b", BADMINTON, new BigDecimal("100000"), "VND"),
                new CourtUnit("cs-t", "Court t", TENNIS, new BigDecimal("200000"), "VND")));
    }

    private BookCourtViewModel viewModel(String sportId) {
        return new BookCourtViewModel(courts, handle(sportId));
    }

    private BookCourtViewModel viewModel(String sportId, String today) {
        Calendar calendar = Calendar.getInstance();
        calendar.clear();
        String[] parts = today.split("-");
        calendar.set(Integer.parseInt(parts[0]), Integer.parseInt(parts[1]) - 1, Integer.parseInt(parts[2]), 12, 0);
        return new BookCourtViewModel(courts, handle(sportId), calendar.getTimeInMillis());
    }

    private static SavedStateHandle handle(String sportId) {
        Map<String, Object> args = new HashMap<>();
        args.put(BookCourtViewModel.ARG_COURT_ID, SlotGridFixtures.VENUE_ID);
        if (sportId != null) {
            args.put(BookCourtViewModel.ARG_SPORT_ID, sportId);
        }
        return new SavedStateHandle(args);
    }
}
