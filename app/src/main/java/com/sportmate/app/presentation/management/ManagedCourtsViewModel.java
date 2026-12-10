package com.sportmate.app.presentation.management;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.sportmate.app.domain.common.AppError;
import com.sportmate.app.domain.common.Cancellable;
import com.sportmate.app.domain.common.ResultCallback;
import com.sportmate.app.domain.model.ManagedCourt;
import com.sportmate.app.domain.repository.CourtManagementRepository;
import com.sportmate.app.presentation.common.UiState;
import com.sportmate.app.presentation.session.SessionManager;

import java.util.List;

import javax.inject.Inject;

import dagger.hilt.android.lifecycle.HiltViewModel;

/** The courts the signed-in Admin (all) or CourtOwner (assigned) manages. */
@HiltViewModel
public final class ManagedCourtsViewModel extends ViewModel {
    private final CourtManagementRepository repository;
    private final SessionManager sessionManager;
    private final MutableLiveData<UiState<List<ManagedCourt>>> courts = new MutableLiveData<>();
    private Cancellable pending;

    @Inject
    public ManagedCourtsViewModel(CourtManagementRepository repository, SessionManager sessionManager) {
        this.repository = repository;
        this.sessionManager = sessionManager;
        load(true);
    }

    /** Success with an empty list is the empty state. */
    public LiveData<UiState<List<ManagedCourt>>> getCourts() {
        return courts;
    }

    /** Only an Admin is offered "Create court"; the backend enforces it. */
    public boolean canCreateCourts() {
        return ManagementAccess.isAdmin(ManagementAccess.currentUser(sessionManager));
    }

    public void retry() {
        UiState<List<ManagedCourt>> current = courts.getValue();
        if (current != null && current.getStatus() == UiState.Status.ERROR) {
            load(true);
        }
    }

    /** Reloads without leaving the list, e.g. when returning from a court that was edited. */
    public void refresh() {
        UiState<List<ManagedCourt>> current = courts.getValue();
        if (current != null && current.getStatus() == UiState.Status.SUCCESS) {
            load(false);
        }
    }

    @Override
    protected void onCleared() {
        if (pending != null) {
            pending.cancel();
        }
    }

    private void load(boolean showLoading) {
        if (pending != null) {
            pending.cancel();
        }
        if (showLoading) {
            courts.setValue(UiState.loading());
        }
        pending = repository.getManagedCourts(new ResultCallback<List<ManagedCourt>>() {
            @Override
            public void onSuccess(List<ManagedCourt> result) {
                courts.setValue(UiState.success(result));
            }

            @Override
            public void onError(@NonNull AppError error) {
                if (showLoading) {
                    courts.setValue(UiState.error(error));
                }
            }
        });
    }
}
