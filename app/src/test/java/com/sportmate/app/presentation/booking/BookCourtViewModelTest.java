package com.sportmate.app.presentation.booking;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;
import androidx.lifecycle.SavedStateHandle;

import com.sportmate.app.domain.common.AppError;
import com.sportmate.app.domain.model.CourtUnit;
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
    public void changingSportOrDayReloadsTheGridAndClearsTheSelection() {
        BookCourtViewModel viewModel = loadedGrid();
        viewModel.tapSlot("cs-a", 0);

        viewModel.selectDate(viewModel.getDates().get(3));

        assertEquals(2, courts.availabilityCalls);
        assertEquals(viewModel.getDates().get(3), courts.lastDate);
        assertNull(viewModel.getSelection().getValue());
        assertNull(viewModel.getChoice().getValue());

        viewModel.selectSport("s-2");
        assertEquals(3, courts.availabilityCalls);
        assertEquals("s-2", courts.lastSportId);

        // Choosing what is already chosen, or a day outside the strip, does nothing.
        viewModel.selectSport("s-2");
        viewModel.selectDate("1999-01-01");
        assertEquals(3, courts.availabilityCalls);
    }

    @Test
    public void selectedSlotsGiveTheChoiceAndItsTotal() {
        BookCourtViewModel viewModel = loadedGrid();

        viewModel.tapSlot("cs-a", 0);
        viewModel.tapSlot("cs-a", 2);

        BookCourtViewModel.Choice choice = viewModel.getChoice().getValue();
        assertEquals("cs-a", choice.unit.getCourtUnitId());
        assertEquals("08:00", choice.startTime());
        assertEquals("09:30", choice.endTime());
        // 100000/h, 100000/h, 160000/h: 50000 + 50000 + 80000.
        assertEquals(new BigDecimal("180000.00"), choice.total);

        viewModel.clearSelection();
        assertNull(viewModel.getChoice().getValue());
    }

    @Test
    public void continuingPassesTheChoiceOnce() {
        BookCourtViewModel viewModel = loadedGrid();
        viewModel.continueToSummary();
        assertNull(viewModel.getShowSummary().getValue());

        viewModel.tapSlot("cs-b", 1);
        viewModel.continueToSummary();

        Event<BookCourtViewModel.Choice> event = viewModel.getShowSummary().getValue();
        BookCourtViewModel.Choice choice = event.getContentIfNotHandled();
        assertEquals("cs-b", choice.unit.getCourtUnitId());
        assertEquals("Court b", choice.unit.getName());
        assertEquals("2099-10-05", choice.date);
        assertEquals("08:30", choice.startTime());
        assertEquals("09:00", choice.endTime());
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
