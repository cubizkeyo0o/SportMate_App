package com.sportmate.app.presentation.management;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;

import com.sportmate.app.domain.common.AppError;
import com.sportmate.app.domain.model.ManagedCourt;
import com.sportmate.app.domain.model.User;
import com.sportmate.app.domain.model.UserRole;
import com.sportmate.app.domain.model.UserStatus;
import com.sportmate.app.presentation.common.UiState;
import com.sportmate.app.testutil.ControllableCourtManagementRepository;
import com.sportmate.app.testutil.Sessions;

import org.junit.Rule;
import org.junit.Test;

import java.util.Collections;
import java.util.List;

public class ManagedCourtsViewModelTest {
    @Rule
    public InstantTaskExecutorRule instantTaskExecutorRule = new InstantTaskExecutorRule();

    private final ControllableCourtManagementRepository repository = new ControllableCourtManagementRepository();

    @Test
    public void loadingThenCourts() {
        ManagedCourtsViewModel viewModel = new ManagedCourtsViewModel(repository, Sessions.signedInAs(UserRole.COURT_OWNER));
        assertEquals(UiState.Status.LOADING, viewModel.getCourts().getValue().getStatus());

        List<ManagedCourt> courts = Collections.singletonList(ControllableCourtManagementRepository.court());
        repository.listCallback.onSuccess(courts);

        assertEquals(UiState.Status.SUCCESS, viewModel.getCourts().getValue().getStatus());
        assertSame(courts, viewModel.getCourts().getValue().getData());
    }

    @Test
    public void errorThenRetry() {
        ManagedCourtsViewModel viewModel = new ManagedCourtsViewModel(repository, Sessions.signedInAs(UserRole.ADMIN));
        repository.listCallback.onError(AppError.of(AppError.Kind.FORBIDDEN));
        assertEquals(UiState.Status.ERROR, viewModel.getCourts().getValue().getStatus());

        viewModel.retry();

        assertEquals(2, repository.listCalls);
        assertEquals(UiState.Status.LOADING, viewModel.getCourts().getValue().getStatus());
    }

    @Test
    public void refreshKeepsTheListAndIgnoresAFailedReload() {
        ManagedCourtsViewModel viewModel = new ManagedCourtsViewModel(repository, Sessions.signedInAs(UserRole.ADMIN));
        List<ManagedCourt> courts = Collections.singletonList(ControllableCourtManagementRepository.court());
        repository.listCallback.onSuccess(courts);

        viewModel.refresh();
        assertEquals(2, repository.listCalls);
        assertEquals(UiState.Status.SUCCESS, viewModel.getCourts().getValue().getStatus());
        repository.listCallback.onError(AppError.of(AppError.Kind.NETWORK));

        assertSame(courts, viewModel.getCourts().getValue().getData());
    }

    @Test
    public void onlyAdminIsOfferedCourtCreation() {
        assertTrue(new ManagedCourtsViewModel(repository, Sessions.signedInAs(UserRole.ADMIN)).canCreateCourts());
        assertFalse(new ManagedCourtsViewModel(repository, Sessions.signedInAs(UserRole.COURT_OWNER)).canCreateCourts());
    }

    @Test
    public void managementIsOfferedToAdminAndCourtOwnerOnly() {
        assertTrue(ManagementAccess.canManageCourts(user(UserRole.ADMIN)));
        assertTrue(ManagementAccess.canManageCourts(user(UserRole.COURT_OWNER)));
        assertFalse(ManagementAccess.canManageCourts(user(UserRole.USER)));
        assertFalse(ManagementAccess.canManageCourts(user(UserRole.UNKNOWN)));
        assertFalse(ManagementAccess.canManageCourts(null));
    }

    @Test
    public void clearingCancelsPendingLoad() {
        ManagedCourtsViewModel viewModel = new ManagedCourtsViewModel(repository, Sessions.signedInAs(UserRole.ADMIN));

        viewModel.onCleared();

        assertEquals(1, repository.cancelled);
    }

    private static User user(UserRole role) {
        return new User("u-1", "alex@example.com", "Alex", null, UserStatus.ACTIVE, role);
    }
}
