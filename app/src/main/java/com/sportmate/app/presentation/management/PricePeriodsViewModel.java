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
import com.sportmate.app.domain.model.ManagedPricePeriod;
import com.sportmate.app.domain.model.PricePeriod;
import com.sportmate.app.domain.repository.CourtManagementRepository;
import com.sportmate.app.presentation.common.Event;
import com.sportmate.app.presentation.common.UiState;
import com.sportmate.app.presentation.common.UiText;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import javax.inject.Inject;

import dagger.hilt.android.lifecycle.HiltViewModel;

/**
 * The hourly prices of one court unit by weekday and time range. Times no period covers use the
 * court unit's default price. After every change the list is reloaded, so it always shows the backend's
 * state; the backend alone decides whether two periods overlap.
 */
@HiltViewModel
public final class PricePeriodsViewModel extends ViewModel {
    public static final String ARG_COURT_ID = "courtId";
    public static final String ARG_COURT_UNIT_ID = "courtUnitId";
    /** Display-only arguments: the court unit's name and default price, shown above the list. */
    public static final String ARG_COURT_UNIT_NAME = "courtUnitName";
    public static final String ARG_DEFAULT_PRICE = "defaultPrice";
    public static final String ARG_CURRENCY = "currency";

    private final CourtManagementRepository repository;
    private final String courtId;
    private final String courtUnitId;
    private final MutableLiveData<UiState<List<ManagedPricePeriod>>> periods = new MutableLiveData<>();
    private final MutableLiveData<Boolean> busy = new MutableLiveData<>(false);
    private final MutableLiveData<Event<UiText>> message = new MutableLiveData<>();
    private Cancellable pendingLoad;
    private Cancellable pendingChange;

    @Inject
    public PricePeriodsViewModel(CourtManagementRepository repository, SavedStateHandle savedStateHandle) {
        this.repository = repository;
        this.courtId = savedStateHandle.get(ARG_COURT_ID);
        this.courtUnitId = savedStateHandle.get(ARG_COURT_UNIT_ID);
        load(true);
    }

    /** By weekday (Sunday first, like the backend), then start time. */
    public LiveData<UiState<List<ManagedPricePeriod>>> getPeriods() {
        return periods;
    }

    /** Whether a change is in flight; changes are not started while one is. */
    public LiveData<Boolean> getBusy() {
        return busy;
    }

    public LiveData<Event<UiText>> getMessage() {
        return message;
    }

    public void retry() {
        UiState<List<ManagedPricePeriod>> current = periods.getValue();
        if (current != null && current.getStatus() == UiState.Status.ERROR) {
            load(true);
        }
    }

    public void add(@NonNull PricePeriod period) {
        if (startChange()) {
            pendingChange = repository.addPricePeriod(courtId, courtUnitId, period,
                    new Change<>(R.string.manage_price_period_added));
        }
    }

    public void update(@NonNull String periodId, @NonNull PricePeriod period) {
        if (startChange()) {
            pendingChange = repository.updatePricePeriod(courtId, courtUnitId, periodId, period,
                    new Change<>(R.string.manage_price_period_saved));
        }
    }

    public void delete(@NonNull String periodId) {
        if (startChange()) {
            pendingChange = repository.deletePricePeriod(courtId, courtUnitId, periodId,
                    new Change<>(R.string.manage_price_period_deleted));
        }
    }

    @Override
    protected void onCleared() {
        cancel(pendingLoad);
        cancel(pendingChange);
    }

    private void load(boolean showLoading) {
        cancel(pendingLoad);
        if (courtId == null || courtUnitId == null) {
            periods.setValue(UiState.error(AppError.of(AppError.Kind.NOT_FOUND)));
            return;
        }
        if (showLoading) {
            periods.setValue(UiState.loading());
        }
        pendingLoad = repository.getPricePeriods(courtId, courtUnitId, new ResultCallback<List<ManagedPricePeriod>>() {
            @Override
            public void onSuccess(List<ManagedPricePeriod> result) {
                periods.setValue(UiState.success(sorted(result)));
            }

            @Override
            public void onError(@NonNull AppError error) {
                periods.setValue(UiState.error(error));
            }
        });
    }

    static List<ManagedPricePeriod> sorted(List<ManagedPricePeriod> periods) {
        List<ManagedPricePeriod> copy = new ArrayList<>(periods);
        Collections.sort(copy, (a, b) -> {
            int day = a.getPeriod().getDay().compareTo(b.getPeriod().getDay());
            return day != 0 ? day : a.getPeriod().getStartsAt().compareTo(b.getPeriod().getStartsAt());
        });
        return Collections.unmodifiableList(copy);
    }

    private boolean startChange() {
        if (Boolean.TRUE.equals(busy.getValue()) || courtId == null || courtUnitId == null) {
            return false;
        }
        busy.setValue(true);
        return true;
    }

    private static void cancel(@Nullable Cancellable cancellable) {
        if (cancellable != null) {
            cancellable.cancel();
        }
    }

    /** Reports the outcome of a change and reloads the list either way. */
    private final class Change<T> implements ResultCallback<T> {
        private final int successMessage;

        Change(int successMessage) {
            this.successMessage = successMessage;
        }

        @Override
        public void onSuccess(T result) {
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
