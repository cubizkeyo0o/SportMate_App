package com.sportmate.app.presentation.management;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;
import androidx.lifecycle.SavedStateHandle;

import com.sportmate.app.R;
import com.sportmate.app.domain.common.AppError;
import com.sportmate.app.domain.model.Booking;
import com.sportmate.app.domain.model.BookingStatus;
import com.sportmate.app.presentation.common.UiState;
import com.sportmate.app.presentation.common.UiText;
import com.sportmate.app.testutil.BookingJson;
import com.sportmate.app.testutil.ControllableBookingRepository;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;

import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class CourtBookingsViewModelTest {
    @Rule
    public InstantTaskExecutorRule instantTaskExecutorRule = new InstantTaskExecutorRule();

    private final ControllableBookingRepository repository = new ControllableBookingRepository();
    private CourtBookingsViewModel viewModel;

    @Before
    public void setUp() {
        SavedStateHandle handle = new SavedStateHandle();
        handle.set(CourtBookingsViewModel.ARG_COURT_ID, BookingJson.COURT_ID);
        viewModel = new CourtBookingsViewModel(repository, handle);
    }

    @Test
    public void loadsTheCourtsBookings() {
        assertEquals(1, repository.courtListCalls);
        assertEquals(BookingJson.COURT_ID, repository.lastCourtId);
        assertEquals(UiState.Status.LOADING, viewModel.getBookings().getValue().getStatus());

        List<Booking> bookings = Collections.singletonList(ControllableBookingRepository.booking(BookingStatus.CONFIRMED));
        repository.courtListCallback.onSuccess(bookings);

        assertSame(bookings, viewModel.getBookings().getValue().getData());
    }

    @Test
    public void errorThenRetry() {
        repository.courtListCallback.onError(AppError.of(AppError.Kind.FORBIDDEN));
        assertEquals(UiState.Status.ERROR, viewModel.getBookings().getValue().getStatus());

        viewModel.retry();

        assertEquals(2, repository.courtListCalls);
    }

    @Test
    public void actionsAreOfferedByStatus() {
        assertTrue(CourtBookingsViewModel.canCancel(ControllableBookingRepository.booking(BookingStatus.PENDING)));
        assertTrue(CourtBookingsViewModel.canCancel(ControllableBookingRepository.booking(BookingStatus.CONFIRMED)));
        assertFalse(CourtBookingsViewModel.canCancel(ControllableBookingRepository.booking(BookingStatus.COMPLETED)));
        assertTrue(CourtBookingsViewModel.canFinish(ControllableBookingRepository.booking(BookingStatus.CONFIRMED)));
        assertFalse(CourtBookingsViewModel.canFinish(ControllableBookingRepository.booking(BookingStatus.PENDING)));
        assertFalse(CourtBookingsViewModel.canFinish(ControllableBookingRepository.booking(BookingStatus.NO_SHOW)));
    }

    @Test
    public void completingReportsAndReloads() {
        repository.courtListCallback.onSuccess(Collections.emptyList());
        Booking booking = ControllableBookingRepository.booking(BookingStatus.CONFIRMED);

        viewModel.perform(booking, CourtBookingsViewModel.Action.COMPLETE);

        assertEquals(1, repository.completeCalls);
        assertEquals(booking.getId(), repository.lastBookingId);
        assertTrue(viewModel.getBusy().getValue());

        repository.completeCallback.onSuccess(ControllableBookingRepository.booking(BookingStatus.COMPLETED));

        assertFalse(viewModel.getBusy().getValue());
        assertEquals(2, repository.courtListCalls);
        assertEquals(UiText.of(R.string.manage_booking_completed), viewModel.getMessage().getValue().getContentIfNotHandled());
    }

    @Test
    public void refusalShowsTheBackendRuleAndReloads() {
        Map<String, List<String>> errors = new HashMap<>();
        errors.put("status", Collections.singletonList("Booking has not ended yet."));
        viewModel.perform(ControllableBookingRepository.booking(BookingStatus.CONFIRMED), CourtBookingsViewModel.Action.NO_SHOW);

        repository.noShowCallback.onError(new AppError(AppError.Kind.VALIDATION, 400, "Invalid", errors));

        assertEquals("Booking has not ended yet.", viewModel.getMessage().getValue().getContentIfNotHandled().getText());
        assertEquals(2, repository.courtListCalls);
    }

    @Test
    public void actionsThatDoNotFitTheStatusOrOverlapAreIgnored() {
        viewModel.perform(ControllableBookingRepository.booking(BookingStatus.PENDING), CourtBookingsViewModel.Action.COMPLETE);
        viewModel.perform(ControllableBookingRepository.booking(BookingStatus.CANCELLED), CourtBookingsViewModel.Action.CANCEL);
        assertEquals(0, repository.completeCalls);
        assertEquals(0, repository.cancelCalls);

        viewModel.perform(ControllableBookingRepository.booking(BookingStatus.PENDING), CourtBookingsViewModel.Action.CANCEL);
        viewModel.perform(ControllableBookingRepository.booking(BookingStatus.CONFIRMED), CourtBookingsViewModel.Action.NO_SHOW);
        assertEquals(1, repository.cancelCalls);
        assertEquals(0, repository.noShowCalls);
    }
}
