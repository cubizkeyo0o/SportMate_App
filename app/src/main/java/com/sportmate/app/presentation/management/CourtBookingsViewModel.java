package com.sportmate.app.presentation.management;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.SavedStateHandle;
import androidx.lifecycle.ViewModel;

import com.sportmate.app.R;
import com.sportmate.app.domain.common.AppError;
import com.sportmate.app.domain.common.Cancellable;
import com.sportmate.app.domain.common.ResultCallback;
import com.sportmate.app.domain.model.Booking;
import com.sportmate.app.domain.model.BookingStatus;
import com.sportmate.app.domain.repository.BookingRepository;
import com.sportmate.app.presentation.common.Event;
import com.sportmate.app.presentation.common.UiState;
import com.sportmate.app.presentation.common.UiText;

import java.util.List;

import javax.inject.Inject;

import dagger.hilt.android.lifecycle.HiltViewModel;

/**
 * The bookings of one managed court, with the manager's actions: cancel (before the start), and mark
 * a confirmed booking completed or no-show (after it ended). Actions are offered by status only; the
 * backend checks the time rules and its message is shown when it refuses. The list is reloaded after
 * every action.
 */
@HiltViewModel
public final class CourtBookingsViewModel extends ViewModel {
    /** Navigation argument: the court whose bookings are shown. */
    public static final String ARG_COURT_ID = "courtId";
    /** Navigation argument: the court's name, shown as the title. */
    public static final String ARG_COURT_NAME = "courtName";

    /** A manager action on a booking. */
    public enum Action {
        CANCEL,
        COMPLETE,
        NO_SHOW
    }

    private final BookingRepository repository;
    private final String courtId;
    private final MutableLiveData<UiState<List<Booking>>> bookings = new MutableLiveData<>();
    private final MutableLiveData<Boolean> busy = new MutableLiveData<>(false);
    private final MutableLiveData<Event<UiText>> message = new MutableLiveData<>();
    private Cancellable pendingLoad;
    private Cancellable pendingAction;

    @Inject
    public CourtBookingsViewModel(BookingRepository repository, SavedStateHandle savedStateHandle) {
        this.repository = repository;
        this.courtId = savedStateHandle.get(ARG_COURT_ID);
        load(true);
    }

    /** Success with an empty list is the empty state. */
    public LiveData<UiState<List<Booking>>> getBookings() {
        return bookings;
    }

    public LiveData<Boolean> getBusy() {
        return busy;
    }

    public LiveData<Event<UiText>> getMessage() {
        return message;
    }

    public void retry() {
        UiState<List<Booking>> current = bookings.getValue();
        if (current != null && current.getStatus() == UiState.Status.ERROR) {
            load(true);
        }
    }

    public void refresh() {
        UiState<List<Booking>> current = bookings.getValue();
        if (current != null && current.getStatus() == UiState.Status.SUCCESS && !isBusy()) {
            load(false);
        }
    }

    /** Pending and Confirmed bookings can be cancelled; the backend allows it only before the start. */
    public static boolean canCancel(@Nullable Booking booking) {
        return booking != null
                && (booking.getStatus() == BookingStatus.PENDING || booking.getStatus() == BookingStatus.CONFIRMED);
    }

    /** Confirmed bookings can be marked completed or no-show; the backend allows it only after the end. */
    public static boolean canFinish(@Nullable Booking booking) {
        return booking != null && booking.getStatus() == BookingStatus.CONFIRMED;
    }

    public void perform(@NonNull Booking booking, @NonNull Action action) {
        if (isBusy()) {
            return;
        }
        switch (action) {
            case CANCEL:
                if (canCancel(booking)) {
                    start();
                    pendingAction = repository.cancel(booking.getId(),
                            new ActionCallback(R.string.manage_booking_cancelled));
                }
                break;
            case COMPLETE:
                if (canFinish(booking)) {
                    start();
                    pendingAction = repository.complete(booking.getId(),
                            new ActionCallback(R.string.manage_booking_completed));
                }
                break;
            case NO_SHOW:
                if (canFinish(booking)) {
                    start();
                    pendingAction = repository.markNoShow(booking.getId(),
                            new ActionCallback(R.string.manage_booking_no_show));
                }
                break;
        }
    }

    @Override
    protected void onCleared() {
        cancel(pendingLoad);
        cancel(pendingAction);
    }

    private void load(boolean showLoading) {
        cancel(pendingLoad);
        if (courtId == null) {
            bookings.setValue(UiState.error(AppError.of(AppError.Kind.NOT_FOUND)));
            return;
        }
        if (showLoading) {
            bookings.setValue(UiState.loading());
        }
        pendingLoad = repository.getCourtBookings(courtId, new ResultCallback<List<Booking>>() {
            @Override
            public void onSuccess(List<Booking> result) {
                bookings.setValue(UiState.success(result));
            }

            @Override
            public void onError(@NonNull AppError error) {
                if (showLoading) {
                    bookings.setValue(UiState.error(error));
                }
            }
        });
    }

    private void start() {
        busy.setValue(true);
    }

    private boolean isBusy() {
        return Boolean.TRUE.equals(busy.getValue());
    }

    private static void cancel(Cancellable cancellable) {
        if (cancellable != null) {
            cancellable.cancel();
        }
    }

    private final class ActionCallback implements ResultCallback<Booking> {
        private final int successMessage;

        ActionCallback(int successMessage) {
            this.successMessage = successMessage;
        }

        @Override
        public void onSuccess(Booking result) {
            busy.setValue(false);
            message.setValue(new Event<>(UiText.of(successMessage)));
            load(false);
        }

        @Override
        public void onError(@NonNull AppError error) {
            busy.setValue(false);
            message.setValue(new Event<>(ManagementMessages.forError(error)));
            load(false);
        }
    }
}
