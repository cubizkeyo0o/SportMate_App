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
import com.sportmate.app.domain.model.ManagedCourt;
import com.sportmate.app.domain.model.ManagedCourtSport;
import com.sportmate.app.domain.model.ManagedOperatingHour;
import com.sportmate.app.domain.model.Sport;
import com.sportmate.app.domain.model.Weekday;
import com.sportmate.app.domain.repository.CourtManagementRepository;
import com.sportmate.app.domain.repository.SportRepository;
import com.sportmate.app.presentation.common.Event;
import com.sportmate.app.presentation.common.UiState;
import com.sportmate.app.presentation.common.UiText;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import javax.inject.Inject;

import dagger.hilt.android.lifecycle.HiltViewModel;

/**
 * One managed court: its details, the sports it offers with their prices, and its weekly operating
 * hours. Each section loads, fails and retries on its own. After every change the changed section
 * is reloaded, so what is shown is always the backend's state; a failed change is reported and the
 * section reloaded too.
 */
@HiltViewModel
public final class ManageCourtViewModel extends ViewModel {
    /** Navigation argument: the court to manage. */
    public static final String ARG_COURT_ID = "courtId";

    private final CourtManagementRepository repository;
    private final SportRepository sportRepository;
    private final String courtId;
    private final MutableLiveData<UiState<ManagedCourt>> court = new MutableLiveData<>();
    private final MutableLiveData<UiState<List<ManagedCourtSport>>> sports = new MutableLiveData<>();
    private final MutableLiveData<UiState<List<ManagedOperatingHour>>> hours = new MutableLiveData<>();
    private final MutableLiveData<List<Sport>> addableSports = new MutableLiveData<>(Collections.emptyList());
    private final MutableLiveData<Boolean> busy = new MutableLiveData<>(false);
    private final MutableLiveData<Event<UiText>> message = new MutableLiveData<>();
    private Cancellable pendingCourt;
    private Cancellable pendingSports;
    private Cancellable pendingHours;
    private Cancellable pendingCatalog;
    private Cancellable pendingChange;
    private List<Sport> activeSports;

    @Inject
    public ManageCourtViewModel(
            CourtManagementRepository repository,
            SportRepository sportRepository,
            SavedStateHandle savedStateHandle) {
        this.repository = repository;
        this.sportRepository = sportRepository;
        this.courtId = savedStateHandle.get(ARG_COURT_ID);
        loadCourt(true);
        loadSports(true);
        loadHours(true);
        loadCatalog();
    }

    public LiveData<UiState<ManagedCourt>> getCourt() {
        return court;
    }

    public LiveData<UiState<List<ManagedCourtSport>>> getSports() {
        return sports;
    }

    public LiveData<UiState<List<ManagedOperatingHour>>> getHours() {
        return hours;
    }

    /** Active sports not yet configured on the court; an inactive configured sport is reactivated by editing it. */
    public LiveData<List<Sport>> getAddableSports() {
        return addableSports;
    }

    /** Whether a change is in flight; changes are not started while one is. */
    public LiveData<Boolean> getBusy() {
        return busy;
    }

    public LiveData<Event<UiText>> getMessage() {
        return message;
    }

    public void retryCourt() {
        if (isError(court.getValue())) {
            loadCourt(true);
        }
    }

    public void retrySports() {
        if (isError(sports.getValue())) {
            loadSports(true);
        }
        if (activeSports == null) {
            loadCatalog();
        }
    }

    public void retryHours() {
        if (isError(hours.getValue())) {
            loadHours(true);
        }
    }

    /** Reloads the court's details without leaving the screen, e.g. after editing them. */
    public void refresh() {
        if (isSuccess(court.getValue())) {
            loadCourt(false);
        }
    }

    public void addSport(String sportId, BigDecimal pricePerHour, String currency) {
        if (startChange()) {
            pendingChange = repository.addCourtSport(courtId, sportId, pricePerHour, currency,
                    new SportChange<>(R.string.manage_sport_added));
        }
    }

    /** Changes price and currency, and offers or stops offering the sport. */
    public void updateSport(String sportId, BigDecimal pricePerHour, String currency, boolean active) {
        if (startChange()) {
            pendingChange = repository.updateCourtSport(courtId, sportId, pricePerHour, currency, active,
                    new SportChange<>(R.string.manage_sport_saved));
        }
    }

    public void addHour(Weekday day, String opensAt, String closesAt) {
        if (startChange()) {
            pendingChange = repository.addOperatingHour(courtId, day, opensAt, closesAt,
                    new HourChange<>(R.string.manage_hour_added));
        }
    }

    public void updateHour(String hourId, Weekday day, String opensAt, String closesAt) {
        if (startChange()) {
            pendingChange = repository.updateOperatingHour(courtId, hourId, day, opensAt, closesAt,
                    new HourChange<>(R.string.manage_hour_saved));
        }
    }

    public void deleteHour(String hourId) {
        if (startChange()) {
            pendingChange = repository.deleteOperatingHour(courtId, hourId,
                    new HourChange<>(R.string.manage_hour_deleted));
        }
    }

    @Override
    protected void onCleared() {
        cancel(pendingCourt);
        cancel(pendingSports);
        cancel(pendingHours);
        cancel(pendingCatalog);
        cancel(pendingChange);
    }

    /** Active sports minus every sport already configured on the court, in catalog order. */
    @NonNull
    static List<Sport> addable(@Nullable List<Sport> active, @Nullable List<ManagedCourtSport> configured) {
        if (active == null || configured == null) {
            return Collections.emptyList();
        }
        Set<String> taken = new HashSet<>();
        for (ManagedCourtSport courtSport : configured) {
            taken.add(courtSport.getSport().getId());
        }
        List<Sport> result = new ArrayList<>();
        for (Sport sport : active) {
            if (!taken.contains(sport.getId())) {
                result.add(sport);
            }
        }
        return Collections.unmodifiableList(result);
    }

    private void loadCourt(boolean showLoading) {
        cancel(pendingCourt);
        if (courtId == null) {
            court.setValue(UiState.error(AppError.of(AppError.Kind.NOT_FOUND)));
            return;
        }
        if (showLoading) {
            court.setValue(UiState.loading());
        }
        pendingCourt = repository.getCourt(courtId, new ResultCallback<ManagedCourt>() {
            @Override
            public void onSuccess(ManagedCourt result) {
                court.setValue(UiState.success(result));
            }

            @Override
            public void onError(@NonNull AppError error) {
                if (showLoading) {
                    court.setValue(UiState.error(error));
                }
            }
        });
    }

    private void loadSports(boolean showLoading) {
        cancel(pendingSports);
        if (courtId == null) {
            sports.setValue(UiState.error(AppError.of(AppError.Kind.NOT_FOUND)));
            return;
        }
        if (showLoading) {
            sports.setValue(UiState.loading());
        }
        pendingSports = repository.getCourtSports(courtId, new ResultCallback<List<ManagedCourtSport>>() {
            @Override
            public void onSuccess(List<ManagedCourtSport> result) {
                sports.setValue(UiState.success(result));
                updateAddable();
            }

            @Override
            public void onError(@NonNull AppError error) {
                sports.setValue(UiState.error(error));
                updateAddable();
            }
        });
    }

    private void loadHours(boolean showLoading) {
        cancel(pendingHours);
        if (courtId == null) {
            hours.setValue(UiState.error(AppError.of(AppError.Kind.NOT_FOUND)));
            return;
        }
        if (showLoading) {
            hours.setValue(UiState.loading());
        }
        pendingHours = repository.getOperatingHours(courtId, new ResultCallback<List<ManagedOperatingHour>>() {
            @Override
            public void onSuccess(List<ManagedOperatingHour> result) {
                hours.setValue(UiState.success(result));
            }

            @Override
            public void onError(@NonNull AppError error) {
                hours.setValue(UiState.error(error));
            }
        });
    }

    // The sports a court can newly offer: active sports (the backend lists only those).
    private void loadCatalog() {
        cancel(pendingCatalog);
        pendingCatalog = sportRepository.getSports(new ResultCallback<List<Sport>>() {
            @Override
            public void onSuccess(List<Sport> result) {
                activeSports = result;
                updateAddable();
            }

            @Override
            public void onError(@NonNull AppError error) {
                activeSports = null;
                updateAddable();
            }
        });
    }

    private void updateAddable() {
        UiState<List<ManagedCourtSport>> current = sports.getValue();
        addableSports.setValue(addable(activeSports, isSuccess(current) ? current.getData() : null));
    }

    private boolean startChange() {
        if (Boolean.TRUE.equals(busy.getValue()) || courtId == null) {
            return false;
        }
        busy.setValue(true);
        return true;
    }

    private static boolean isError(@Nullable UiState<?> state) {
        return state != null && state.getStatus() == UiState.Status.ERROR;
    }

    private static boolean isSuccess(@Nullable UiState<?> state) {
        return state != null && state.getStatus() == UiState.Status.SUCCESS;
    }

    private static void cancel(Cancellable cancellable) {
        if (cancellable != null) {
            cancellable.cancel();
        }
    }

    /** Reports the outcome of a change to the court's sports and reloads them either way. */
    private final class SportChange<T> implements ResultCallback<T> {
        private final int successMessage;

        SportChange(int successMessage) {
            this.successMessage = successMessage;
        }

        @Override
        public void onSuccess(T result) {
            busy.setValue(false);
            message.setValue(new Event<>(UiText.of(successMessage)));
            loadSports(false);
        }

        @Override
        public void onError(@NonNull AppError error) {
            busy.setValue(false);
            message.setValue(new Event<>(ManagementMessages.forError(error)));
            loadSports(false);
        }
    }

    /** Reports the outcome of a change to the court's operating hours and reloads them either way. */
    private final class HourChange<T> implements ResultCallback<T> {
        private final int successMessage;

        HourChange(int successMessage) {
            this.successMessage = successMessage;
        }

        @Override
        public void onSuccess(T result) {
            busy.setValue(false);
            message.setValue(new Event<>(UiText.of(successMessage)));
            loadHours(false);
        }

        @Override
        public void onError(@NonNull AppError error) {
            busy.setValue(false);
            message.setValue(new Event<>(ManagementMessages.forError(error)));
            loadHours(false);
        }
    }
}
