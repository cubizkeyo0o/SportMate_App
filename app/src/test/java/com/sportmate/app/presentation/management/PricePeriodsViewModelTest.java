package com.sportmate.app.presentation.management;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;
import androidx.lifecycle.SavedStateHandle;

import com.sportmate.app.R;
import com.sportmate.app.domain.common.AppError;
import com.sportmate.app.domain.model.ManagedPricePeriod;
import com.sportmate.app.domain.model.PricePeriod;
import com.sportmate.app.domain.model.Weekday;
import com.sportmate.app.presentation.common.UiState;
import com.sportmate.app.presentation.common.UiText;
import com.sportmate.app.testutil.ControllableCourtManagementRepository;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class PricePeriodsViewModelTest {
    private static final PricePeriod EVENING = new PricePeriod(Weekday.TUESDAY, "17:00", "21:00", new BigDecimal("160000"));

    @Rule
    public InstantTaskExecutorRule instantTaskExecutorRule = new InstantTaskExecutorRule();

    private final ControllableCourtManagementRepository repository = new ControllableCourtManagementRepository();
    private PricePeriodsViewModel viewModel;

    @Before
    public void setUp() {
        Map<String, Object> args = new HashMap<>();
        args.put(PricePeriodsViewModel.ARG_COURT_ID, "c-1");
        args.put(PricePeriodsViewModel.ARG_COURT_UNIT_ID, "u-1");
        viewModel = new PricePeriodsViewModel(repository, new SavedStateHandle(args));
    }

    @Test
    public void loadsAndSortsByDayThenStart() {
        assertEquals("u-1", repository.lastCourtUnitId);
        assertEquals(UiState.Status.LOADING, status());

        repository.pricePeriodsCallback.onSuccess(Arrays.asList(
                period("p-3", Weekday.SATURDAY, "06:00"),
                period("p-2", Weekday.TUESDAY, "17:00"),
                period("p-1", Weekday.TUESDAY, "06:00"),
                period("p-0", Weekday.SUNDAY, "08:00")));

        List<ManagedPricePeriod> periods = viewModel.getPeriods().getValue().getData();
        assertEquals(Arrays.asList("p-0", "p-1", "p-2", "p-3"),
                Arrays.asList(periods.get(0).getId(), periods.get(1).getId(), periods.get(2).getId(), periods.get(3).getId()));
    }

    @Test
    public void addReportsAndReloadsAndOnlyOneChangeRunsAtATime() {
        repository.pricePeriodsCallback.onSuccess(Collections.emptyList());

        viewModel.add(EVENING);
        viewModel.add(EVENING);

        assertEquals(1, repository.addPriceCalls);
        assertTrue(viewModel.getBusy().getValue());
        assertEquals(EVENING, repository.lastPeriod);

        repository.priceChangeCallback.onSuccess(new ManagedPricePeriod("p-1", EVENING));

        assertFalse(viewModel.getBusy().getValue());
        assertEquals(UiText.of(R.string.manage_price_period_added), viewModel.getMessage().getValue().getContentIfNotHandled());
        assertEquals(2, repository.pricePeriodsCalls);
        // A reload after a change keeps the current list on screen.
        assertEquals(UiState.Status.SUCCESS, status());
    }

    @Test
    public void aRejectedChangeShowsTheBackendMessageAndReloads() {
        repository.pricePeriodsCallback.onSuccess(Collections.emptyList());
        viewModel.update("p-1", EVENING);
        assertEquals("p-1", repository.lastPeriodId);

        Map<String, List<String>> fields = new HashMap<>();
        fields.put("starts_at", Collections.singletonList("The period overlaps 17:00-21:00 on Tuesday."));
        repository.priceChangeCallback.onError(new AppError(AppError.Kind.VALIDATION, 400, null, fields));

        assertEquals(UiText.raw("The period overlaps 17:00-21:00 on Tuesday."),
                viewModel.getMessage().getValue().getContentIfNotHandled());
        assertEquals(2, repository.pricePeriodsCalls);
    }

    @Test
    public void deleteUsesThePeriodId() {
        repository.pricePeriodsCallback.onSuccess(Collections.emptyList());

        viewModel.delete("p-9");
        repository.deletePriceCallback.onSuccess(null);

        assertEquals("p-9", repository.lastPeriodId);
        assertEquals(UiText.of(R.string.manage_price_period_deleted), viewModel.getMessage().getValue().getContentIfNotHandled());
    }

    @Test
    public void loadFailureRetries() {
        repository.pricePeriodsCallback.onError(AppError.of(AppError.Kind.NETWORK));
        assertEquals(UiState.Status.ERROR, status());

        viewModel.retry();

        assertEquals(2, repository.pricePeriodsCalls);
        assertEquals(UiState.Status.LOADING, status());
    }

    @Test
    public void missingArgumentsAreNotFound() {
        PricePeriodsViewModel missing = new PricePeriodsViewModel(repository, new SavedStateHandle());

        assertEquals(AppError.Kind.NOT_FOUND, missing.getPeriods().getValue().getError().getKind());
        missing.add(EVENING);
        assertEquals(0, repository.addPriceCalls);
    }

    private static ManagedPricePeriod period(String id, Weekday day, String startsAt) {
        return new ManagedPricePeriod(id, new PricePeriod(day, startsAt, "23:00", BigDecimal.ONE));
    }

    private UiState.Status status() {
        return viewModel.getPeriods().getValue().getStatus();
    }
}
