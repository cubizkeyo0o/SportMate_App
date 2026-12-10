package com.sportmate.app.presentation.management;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;
import androidx.lifecycle.SavedStateHandle;

import com.sportmate.app.R;
import com.sportmate.app.domain.common.AppError;
import com.sportmate.app.domain.model.ManagedCourt;
import com.sportmate.app.domain.model.Sport;
import com.sportmate.app.domain.model.Weekday;
import com.sportmate.app.presentation.common.UiState;
import com.sportmate.app.presentation.common.UiText;
import com.sportmate.app.testutil.ControllableCourtManagementRepository;
import com.sportmate.app.testutil.ControllableProfileRepositories;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

public class ManageCourtViewModelTest {
    private static final String COURT_ID = ControllableCourtManagementRepository.COURT_ID;

    @Rule
    public InstantTaskExecutorRule instantTaskExecutorRule = new InstantTaskExecutorRule();

    private final ControllableCourtManagementRepository repository = new ControllableCourtManagementRepository();
    private final ControllableProfileRepositories.Sports catalog = new ControllableProfileRepositories.Sports();
    private ManageCourtViewModel viewModel;

    @Before
    public void setUp() {
        SavedStateHandle handle = new SavedStateHandle();
        handle.set(ManageCourtViewModel.ARG_COURT_ID, COURT_ID);
        viewModel = new ManageCourtViewModel(repository, catalog, handle);
    }

    @Test
    public void everySectionLoadsOnItsOwn() {
        assertEquals(1, repository.getCalls);
        assertEquals(1, repository.sportsCalls);
        assertEquals(1, repository.hoursCalls);
        assertEquals(1, catalog.calls);
        assertEquals(COURT_ID, repository.lastCourtId);

        ManagedCourt court = ControllableCourtManagementRepository.court();
        repository.getCallback.onSuccess(court);
        repository.hoursCallback.onError(AppError.of(AppError.Kind.NETWORK));

        assertSame(court, viewModel.getCourt().getValue().getData());
        assertEquals(UiState.Status.LOADING, viewModel.getCourtUnits().getValue().getStatus());
        assertEquals(UiState.Status.ERROR, viewModel.getHours().getValue().getStatus());

        viewModel.retryHours();
        viewModel.retryCourt();
        assertEquals(2, repository.hoursCalls);
        assertEquals(1, repository.getCalls);
    }

    @Test
    public void everyActiveSportCanGetANewCourtUnit() {
        assertTrue(viewModel.getAddableSports().getValue().isEmpty());

        // A venue may have several courts of one sport, so configured sports stay addable.
        repository.sportsCallback.onSuccess(Collections.singletonList(
                ControllableCourtManagementRepository.courtUnit("s-2", "Tennis", true)));
        catalog.callback.onSuccess(Arrays.asList(sport("s-1", "Badminton"), sport("s-2", "Tennis")));

        List<Sport> addable = viewModel.getAddableSports().getValue();
        assertEquals(2, addable.size());
        assertEquals("s-2", addable.get(1).getId());
    }

    @Test
    public void addingACourtUnitReloadsTheUnitsAndReports() {
        repository.sportsCallback.onSuccess(Collections.emptyList());

        viewModel.addCourtUnit("Court 1", "s-1", new BigDecimal("150000"), "VND");

        assertEquals(1, repository.addSportCalls);
        assertEquals("Court 1", repository.lastName);
        assertEquals("s-1", repository.lastSportId);
        assertEquals("VND", repository.lastCurrency);
        assertTrue(viewModel.getBusy().getValue());

        repository.sportChangeCallback.onSuccess(ControllableCourtManagementRepository.courtUnit("s-1", "Badminton", true));

        assertFalse(viewModel.getBusy().getValue());
        assertEquals(2, repository.sportsCalls);
        assertEquals(UiText.of(R.string.manage_sport_added), viewModel.getMessage().getValue().getContentIfNotHandled());
        // The reload keeps the current list on screen.
        assertEquals(UiState.Status.SUCCESS, viewModel.getCourtUnits().getValue().getStatus());
    }

    @Test
    public void failedChangeShowsTheBackendMessageAndReloads() {
        repository.hoursCallback.onSuccess(Collections.emptyList());
        viewModel.addHour(Weekday.MONDAY, "11:00", "13:00");

        repository.hourChangeCallback.onError(
                new AppError(AppError.Kind.CONFLICT, 409, "The period overlaps 06:00-12:00 on Monday.", null));

        assertFalse(viewModel.getBusy().getValue());
        assertEquals(2, repository.hoursCalls);
        assertEquals("The period overlaps 06:00-12:00 on Monday.",
                viewModel.getMessage().getValue().getContentIfNotHandled().getText());
    }

    @Test
    public void onlyOneChangeAtATime() {
        viewModel.updateCourtUnit("u-s-1", "Court A", BigDecimal.TEN, "VND", false);
        viewModel.addHour(Weekday.SUNDAY, "06:00", "08:00");
        viewModel.deleteHour("h-1");

        assertEquals(1, repository.updateSportCalls);
        assertEquals("u-s-1", repository.lastCourtUnitId);
        assertEquals("Court A", repository.lastName);
        assertFalse(repository.lastActive);
        assertEquals(0, repository.addHourCalls);
        assertEquals(0, repository.deleteHourCalls);
    }

    @Test
    public void updatingAndDeletingHoursTargetTheHour() {
        viewModel.updateHour("h-1", Weekday.FRIDAY, "07:00", "09:00");
        assertEquals("h-1", repository.lastHourId);
        assertEquals(Weekday.FRIDAY, repository.lastDay);
        repository.hourChangeCallback.onSuccess(
                ControllableCourtManagementRepository.hour("h-1", Weekday.FRIDAY, "07:00", "09:00"));
        assertEquals(UiText.of(R.string.manage_hour_saved), viewModel.getMessage().getValue().getContentIfNotHandled());

        viewModel.deleteHour("h-1");
        repository.deleteHourCallback.onSuccess(null);

        assertEquals(UiText.of(R.string.manage_hour_deleted), viewModel.getMessage().getValue().getContentIfNotHandled());
        assertEquals(3, repository.hoursCalls);
    }

    @Test
    public void refreshReloadsTheCourtWithoutLeavingIt() {
        ManagedCourt court = ControllableCourtManagementRepository.court();
        repository.getCallback.onSuccess(court);

        viewModel.refresh();
        repository.getCallback.onError(AppError.of(AppError.Kind.NETWORK));

        assertEquals(2, repository.getCalls);
        assertSame(court, viewModel.getCourt().getValue().getData());
    }

    @Test
    public void clearingCancelsEverythingPending() {
        viewModel.onCleared();

        assertEquals(4, repository.cancelled + catalog.cancelled);
    }

    private static Sport sport(String id, String name) {
        return new Sport(id, name, name.toLowerCase());
    }

}
