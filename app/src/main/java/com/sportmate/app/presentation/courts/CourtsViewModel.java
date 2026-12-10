package com.sportmate.app.presentation.courts;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.sportmate.app.domain.common.AppError;
import com.sportmate.app.domain.common.Cancellable;
import com.sportmate.app.domain.common.ResultCallback;
import com.sportmate.app.domain.model.Court;
import com.sportmate.app.domain.model.Sport;
import com.sportmate.app.domain.repository.CourtDiscoveryRepository;
import com.sportmate.app.domain.repository.SportRepository;
import com.sportmate.app.presentation.common.UiState;

import java.util.Collections;
import java.util.List;

import javax.inject.Inject;

import dagger.hilt.android.lifecycle.HiltViewModel;

/** The list of discoverable courts, optionally only those offering one sport. */
@HiltViewModel
public final class CourtsViewModel extends ViewModel {
    private final CourtDiscoveryRepository repository;
    private final MutableLiveData<UiState<List<Court>>> courts = new MutableLiveData<>();
    private final MutableLiveData<List<Sport>> sports = new MutableLiveData<>(Collections.emptyList());
    private final MutableLiveData<String> sportFilter = new MutableLiveData<>();
    private Cancellable pending;
    private Cancellable pendingSports;
    private int generation;

    @Inject
    public CourtsViewModel(CourtDiscoveryRepository repository, SportRepository sportRepository) {
        this.repository = repository;
        // The filter is optional: if sports cannot be loaded the list still works unfiltered.
        pendingSports = sportRepository.getSports(new ResultCallback<List<Sport>>() {
            @Override
            public void onSuccess(List<Sport> result) {
                sports.setValue(result);
            }

            @Override
            public void onError(@NonNull AppError error) {
                sports.setValue(Collections.emptyList());
            }
        });
        load();
    }

    /** Success with an empty list is the empty state. */
    public LiveData<UiState<List<Court>>> getCourts() {
        return courts;
    }

    /** The sports offered as filters; empty until loaded. */
    public LiveData<List<Sport>> getSports() {
        return sports;
    }

    /** The sport the list is filtered by, or null for every court. */
    public LiveData<String> getSportFilter() {
        return sportFilter;
    }

    /** Filters by a sport, or shows every court with null. */
    public void selectSport(@Nullable String sportId) {
        String current = sportFilter.getValue();
        if (current == null ? sportId != null : !current.equals(sportId)) {
            sportFilter.setValue(sportId);
            load();
        }
    }

    public void retry() {
        UiState<List<Court>> current = courts.getValue();
        if (current != null && current.getStatus() == UiState.Status.ERROR) {
            load();
        }
    }

    @Override
    protected void onCleared() {
        cancel(pending);
        cancel(pendingSports);
    }

    private void load() {
        cancel(pending);
        int request = ++generation;
        courts.setValue(UiState.loading());
        ResultCallback<List<Court>> callback = new ResultCallback<List<Court>>() {
            @Override
            public void onSuccess(List<Court> result) {
                if (request == generation) {
                    courts.setValue(UiState.success(result));
                }
            }

            @Override
            public void onError(@NonNull AppError error) {
                if (request == generation) {
                    courts.setValue(UiState.error(error));
                }
            }
        };
        String sportId = sportFilter.getValue();
        pending = sportId == null
                ? repository.getCourts(callback)
                : repository.getCourtsForSport(sportId, callback);
    }

    private static void cancel(Cancellable cancellable) {
        if (cancellable != null) {
            cancellable.cancel();
        }
    }
}
