package com.sportmate.app.presentation.management;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;
import androidx.lifecycle.SavedStateHandle;

import com.sportmate.app.R;
import com.sportmate.app.domain.common.AppError;
import com.sportmate.app.domain.model.CourtOwner;
import com.sportmate.app.domain.model.CourtStatus;
import com.sportmate.app.domain.model.ManagedCourt;
import com.sportmate.app.domain.model.UserRole;
import com.sportmate.app.presentation.common.UiState;
import com.sportmate.app.presentation.common.UiText;
import com.sportmate.app.testutil.ControllableCourtManagementRepository;
import com.sportmate.app.testutil.Sessions;

import org.junit.Rule;
import org.junit.Test;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class CourtFormViewModelTest {
    private static final String COURT_ID = ControllableCourtManagementRepository.COURT_ID;
    private static final String OWNER_ID = ControllableCourtManagementRepository.OWNER_ID;
    private static final String OTHER_OWNER_ID = "9a8b7c6d-5e4f-4a3b-8c2d-1e0f9a8b7c6d";

    @Rule
    public InstantTaskExecutorRule instantTaskExecutorRule = new InstantTaskExecutorRule();

    private final ControllableCourtManagementRepository repository = new ControllableCourtManagementRepository();

    // --- Creating (Admin) ---

    @Test
    public void adminCreatingLoadsOwnersOnly() {
        CourtFormViewModel viewModel = create(UserRole.ADMIN, null);

        assertTrue(viewModel.isCreating());
        assertTrue(viewModel.canChooseOwner());
        assertEquals(0, repository.getCalls);
        assertEquals(1, repository.ownersCalls);
        assertEquals(UiState.Status.LOADING, viewModel.getData().getValue().getStatus());

        repository.ownersCallback.onSuccess(owners());

        CourtFormViewModel.FormData data = viewModel.getData().getValue().getData();
        assertNull(data.court);
        assertEquals(2, data.ownerOptions.size());
        assertEquals(OWNER_ID, data.ownerOptions.get(0).ownerId);
        assertEquals(-1, data.selectedOwner);
        assertNull(viewModel.getFillForm().getValue());
    }

    @Test
    public void createSendsTheChosenOwnerAndTrimmedDetails() {
        CourtFormViewModel viewModel = create(UserRole.ADMIN, null);
        repository.ownersCallback.onSuccess(owners());

        viewModel.save(" Court A ", " ", "12 Tran Hung Dao", "Hanoi", "21.028511", "105.804817", "Asia/Ho_Chi_Minh",
                false, 1);

        assertEquals(1, repository.createCalls);
        assertEquals(OTHER_OWNER_ID, repository.lastOwnerId);
        assertEquals("Court A", repository.lastDetails.getName());
        assertNull(repository.lastDetails.getDescription());
        assertEquals(new BigDecimal("21.028511"), repository.lastDetails.getLatitude());
        assertTrue(viewModel.getForm().getValue().isLoading());

        ManagedCourt created = ControllableCourtManagementRepository.court();
        repository.saveCallback.onSuccess(created);

        assertFalse(viewModel.getForm().getValue().isLoading());
        assertSame(created, viewModel.getSaved().getValue().getContentIfNotHandled());
    }

    @Test
    public void createWithoutOwnerIsRejectedLocally() {
        CourtFormViewModel viewModel = create(UserRole.ADMIN, null);
        repository.ownersCallback.onSuccess(owners());

        viewModel.save("Court A", "", "12 Tran Hung Dao", "Hanoi", "21", "105", "Asia/Ho_Chi_Minh", true, -1);

        assertEquals(0, repository.createCalls);
        assertEquals(UiText.of(R.string.manage_error_owner_required),
                viewModel.getForm().getValue().getFieldError(CourtManagementInputRules.FIELD_OWNER));
    }

    @Test
    public void invalidFieldsAreNotSent() {
        CourtFormViewModel viewModel = create(UserRole.ADMIN, null);
        repository.ownersCallback.onSuccess(owners());

        viewModel.save("", "", "", "", "91", "0", "", true, 0);

        assertEquals(0, repository.createCalls);
        assertNotNull(viewModel.getForm().getValue().getFieldError(CourtManagementInputRules.FIELD_NAME));
        assertNotNull(viewModel.getForm().getValue().getFieldError(CourtManagementInputRules.FIELD_LATITUDE));
    }

    @Test
    public void backendValidationLandsOnTheField() {
        CourtFormViewModel viewModel = create(UserRole.ADMIN, null);
        repository.ownersCallback.onSuccess(owners());
        viewModel.save("Court A", "", "12 Tran Hung Dao", "Hanoi", "21", "105", "Mars/Olympus", true, 0);

        Map<String, List<String>> fieldErrors = new HashMap<>();
        fieldErrors.put("time_zone_id", Collections.singletonList("Time zone must be a valid IANA time zone identifier."));
        repository.saveCallback.onError(new AppError(AppError.Kind.VALIDATION, 400, "Invalid", fieldErrors));

        assertEquals("Time zone must be a valid IANA time zone identifier.",
                viewModel.getForm().getValue().getFieldError(CourtManagementInputRules.FIELD_TIME_ZONE).getText());
        assertNull(viewModel.getForm().getValue().getError());
    }

    // --- Editing ---

    @Test
    public void courtOwnerEditsWithoutOwnerPickerAndSendsStatus() {
        CourtFormViewModel viewModel = create(UserRole.COURT_OWNER, COURT_ID);

        assertFalse(viewModel.isCreating());
        assertFalse(viewModel.canChooseOwner());
        assertEquals(0, repository.ownersCalls);
        assertEquals(COURT_ID, repository.lastCourtId);
        ManagedCourt court = ControllableCourtManagementRepository.court();
        repository.getCallback.onSuccess(court);

        CourtFormViewModel.FormData data = viewModel.getData().getValue().getData();
        assertSame(court, data.court);
        assertTrue(data.ownerOptions.isEmpty());
        assertSame(court, viewModel.getFillForm().getValue().getContentIfNotHandled());

        viewModel.save("Court A", "Indoor", "12 Tran Hung Dao", "Hanoi", "21", "105", "Asia/Ho_Chi_Minh", false, 0);

        assertEquals(1, repository.updateCalls);
        assertEquals(CourtStatus.INACTIVE, repository.lastStatus);
        assertNull(repository.lastOwnerId);
    }

    @Test
    public void adminEditingPreselectsTheOwnerAndSendsOnlyADifferentOne() {
        CourtFormViewModel viewModel = create(UserRole.ADMIN, COURT_ID);
        repository.ownersCallback.onSuccess(owners());
        assertEquals(UiState.Status.LOADING, viewModel.getData().getValue().getStatus());
        repository.getCallback.onSuccess(ControllableCourtManagementRepository.court());

        CourtFormViewModel.FormData data = viewModel.getData().getValue().getData();
        assertEquals(0, data.selectedOwner);

        viewModel.save("Court A", "", "12 Tran Hung Dao", "Hanoi", "21", "105", "Asia/Ho_Chi_Minh", true, 0);
        assertNull(repository.lastOwnerId);
        assertEquals(CourtStatus.ACTIVE, repository.lastStatus);
        repository.saveCallback.onSuccess(ControllableCourtManagementRepository.court());

        viewModel.save("Court A", "", "12 Tran Hung Dao", "Hanoi", "21", "105", "Asia/Ho_Chi_Minh", true, 1);
        assertEquals(OTHER_OWNER_ID, repository.lastOwnerId);
    }

    @Test
    public void ownerWhoIsNoLongerAssignableCanBeKept() {
        List<CourtFormViewModel.OwnerOption> options = CourtFormViewModel.ownerOptions(
                Collections.singletonList(ControllableCourtManagementRepository.owner(OTHER_OWNER_ID, "Lan")), OWNER_ID);

        assertEquals(2, options.size());
        assertNull(options.get(0).ownerId);
        assertEquals(UiText.of(R.string.manage_owner_keep_current), options.get(0).label);
        assertEquals(OTHER_OWNER_ID, options.get(1).ownerId);

        CourtFormViewModel viewModel = create(UserRole.ADMIN, COURT_ID);
        repository.ownersCallback.onSuccess(Collections.singletonList(
                ControllableCourtManagementRepository.owner(OTHER_OWNER_ID, "Lan")));
        repository.getCallback.onSuccess(ControllableCourtManagementRepository.court());
        assertEquals(0, viewModel.getData().getValue().getData().selectedOwner);

        viewModel.save("Court A", "", "12 Tran Hung Dao", "Hanoi", "21", "105", "Asia/Ho_Chi_Minh", true, 0);
        assertNull(repository.lastOwnerId);
    }

    @Test
    public void eitherLoadFailingIsAnErrorAndRetryLoadsBothAgain() {
        CourtFormViewModel viewModel = create(UserRole.ADMIN, COURT_ID);
        repository.getCallback.onError(AppError.of(AppError.Kind.FORBIDDEN));

        assertEquals(UiState.Status.ERROR, viewModel.getData().getValue().getStatus());
        assertEquals(AppError.Kind.FORBIDDEN, viewModel.getData().getValue().getError().getKind());

        viewModel.retry();

        assertEquals(2, repository.getCalls);
        assertEquals(2, repository.ownersCalls);
        assertEquals(UiState.Status.LOADING, viewModel.getData().getValue().getStatus());
    }

    @Test
    public void saveIsIgnoredUntilLoadedAndWhileSaving() {
        CourtFormViewModel viewModel = create(UserRole.COURT_OWNER, COURT_ID);
        viewModel.save("Court A", "", "a", "b", "0", "0", "UTC", true, -1);
        assertEquals(0, repository.updateCalls);

        repository.getCallback.onSuccess(ControllableCourtManagementRepository.court());
        viewModel.save("Court A", "", "a", "b", "0", "0", "UTC", true, -1);
        viewModel.save("Court A", "", "a", "b", "0", "0", "UTC", true, -1);
        assertEquals(1, repository.updateCalls);
    }

    private CourtFormViewModel create(UserRole role, String courtId) {
        SavedStateHandle handle = new SavedStateHandle();
        if (courtId != null) {
            handle.set(CourtFormViewModel.ARG_COURT_ID, courtId);
        }
        return new CourtFormViewModel(repository, Sessions.signedInAs(role), handle);
    }

    private static List<CourtOwner> owners() {
        return Arrays.asList(
                ControllableCourtManagementRepository.owner(OWNER_ID, "Minh"),
                ControllableCourtManagementRepository.owner(OTHER_OWNER_ID, "Lan"));
    }
}
