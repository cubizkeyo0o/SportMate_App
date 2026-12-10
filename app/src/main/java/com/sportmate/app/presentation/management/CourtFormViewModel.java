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
import com.sportmate.app.domain.model.CourtDetails;
import com.sportmate.app.domain.model.CourtOwner;
import com.sportmate.app.domain.model.CourtStatus;
import com.sportmate.app.domain.model.ManagedCourt;
import com.sportmate.app.domain.repository.CourtManagementRepository;
import com.sportmate.app.presentation.common.Event;
import com.sportmate.app.presentation.common.FormState;
import com.sportmate.app.presentation.common.UiState;
import com.sportmate.app.presentation.common.UiText;
import com.sportmate.app.presentation.session.SessionManager;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import javax.inject.Inject;

import dagger.hilt.android.lifecycle.HiltViewModel;

/**
 * Creates a court (Admin) or edits one (Admin or its CourtOwner). Without a court id the form
 * creates. An Admin also chooses the owner from the users the backend says can be assigned; a
 * CourtOwner never sees or sends the owner. Status can be changed only when editing (new courts start
 * active).
 */
@HiltViewModel
public final class CourtFormViewModel extends ViewModel {
    /** Navigation argument: the court to edit; absent or empty to create a court. */
    public static final String ARG_COURT_ID = "courtId";

    static final Set<String> FIELDS = Collections.unmodifiableSet(new HashSet<>(Arrays.asList(
            CourtManagementInputRules.FIELD_OWNER,
            CourtManagementInputRules.FIELD_NAME,
            CourtManagementInputRules.FIELD_DESCRIPTION,
            CourtManagementInputRules.FIELD_ADDRESS,
            CourtManagementInputRules.FIELD_CITY,
            CourtManagementInputRules.FIELD_LATITUDE,
            CourtManagementInputRules.FIELD_LONGITUDE,
            CourtManagementInputRules.FIELD_TIME_ZONE)));

    /** Suggested for new courts; the backend accepts any IANA time zone. */
    public static final String DEFAULT_TIME_ZONE = "Asia/Ho_Chi_Minh";

    /** One entry of the owner picker. A null id keeps the court's current owner. */
    public static final class OwnerOption {
        @Nullable
        public final String ownerId;
        public final UiText label;

        OwnerOption(@Nullable String ownerId, UiText label) {
            this.ownerId = ownerId;
            this.label = label;
        }
    }

    /** What the form needs before it can be shown. */
    public static final class FormData {
        /** Null when creating. */
        @Nullable
        public final ManagedCourt court;
        /** Empty unless the caller is an Admin. */
        public final List<OwnerOption> ownerOptions;
        /** Position of the court's current owner in {@link #ownerOptions}, or -1 for none. */
        public final int selectedOwner;

        FormData(@Nullable ManagedCourt court, List<OwnerOption> ownerOptions, int selectedOwner) {
            this.court = court;
            this.ownerOptions = ownerOptions;
            this.selectedOwner = selectedOwner;
        }
    }

    private final CourtManagementRepository repository;
    private final String courtId;
    private final boolean admin;
    private final MutableLiveData<UiState<FormData>> data = new MutableLiveData<>();
    private final MutableLiveData<FormState> form = new MutableLiveData<>(FormState.idle());
    private final MutableLiveData<Event<ManagedCourt>> fillForm = new MutableLiveData<>();
    private final MutableLiveData<Event<ManagedCourt>> saved = new MutableLiveData<>();
    private Cancellable pendingCourt;
    private Cancellable pendingOwners;
    private Cancellable pendingSave;
    private ManagedCourt loadedCourt;
    private List<CourtOwner> loadedOwners;
    private boolean courtLoaded;
    private boolean ownersLoaded;
    private boolean failed;

    @Inject
    public CourtFormViewModel(
            CourtManagementRepository repository,
            SessionManager sessionManager,
            SavedStateHandle savedStateHandle) {
        this.repository = repository;
        String id = savedStateHandle.get(ARG_COURT_ID);
        this.courtId = id == null || id.isEmpty() ? null : id;
        this.admin = ManagementAccess.isAdmin(ManagementAccess.currentUser(sessionManager));
        load();
    }

    public boolean isCreating() {
        return courtId == null;
    }

    /** Whether the owner picker is shown: Admin only. */
    public boolean canChooseOwner() {
        return admin;
    }

    public LiveData<UiState<FormData>> getData() {
        return data;
    }

    public LiveData<FormState> getForm() {
        return form;
    }

    /** Fires once with the court to put in the fields after it loaded (editing only). */
    public LiveData<Event<ManagedCourt>> getFillForm() {
        return fillForm;
    }

    /** Fires with the backend's court after a successful save. */
    public LiveData<Event<ManagedCourt>> getSaved() {
        return saved;
    }

    public void retry() {
        UiState<FormData> current = data.getValue();
        if (current != null && current.getStatus() == UiState.Status.ERROR) {
            load();
        }
    }

    public void onFieldEdited(String field) {
        FormState current = currentForm();
        if (!current.isLoading()) {
            form.setValue(current.withoutFieldError(field));
        }
    }

    /**
     * @param active      the status switch; ignored when creating
     * @param ownerOption position in {@link FormData#ownerOptions}, or -1; ignored unless Admin
     */
    public void save(
            String name,
            String description,
            String address,
            String city,
            String latitude,
            String longitude,
            String timeZoneId,
            boolean active,
            int ownerOption) {
        FormData formData = currentData();
        if (currentForm().isLoading() || formData == null) {
            return;
        }
        Map<String, UiText> errors = CourtManagementInputRules.validateCourt(
                name, description, address, city, latitude, longitude, timeZoneId);
        String chosenOwnerId = admin && ownerOption >= 0 && ownerOption < formData.ownerOptions.size()
                ? formData.ownerOptions.get(ownerOption).ownerId
                : null;
        if (isCreating() && chosenOwnerId == null) {
            errors.put(CourtManagementInputRules.FIELD_OWNER, UiText.of(R.string.manage_error_owner_required));
        }
        if (!errors.isEmpty()) {
            form.setValue(FormState.invalid(errors));
            return;
        }

        CourtDetails details = CourtManagementInputRules.toDetails(
                name, description, address, city, latitude, longitude, timeZoneId);
        form.setValue(FormState.loading());
        ResultCallback<ManagedCourt> callback = new ResultCallback<ManagedCourt>() {
            @Override
            public void onSuccess(ManagedCourt court) {
                form.setValue(FormState.idle());
                saved.setValue(new Event<>(court));
            }

            @Override
            public void onError(@NonNull AppError error) {
                form.setValue(FormState.fromError(error, FIELDS));
            }
        };
        if (isCreating()) {
            pendingSave = repository.createCourt(chosenOwnerId, details, callback);
        } else {
            // Only a different owner is sent; null keeps the current one.
            String newOwnerId = chosenOwnerId != null && !chosenOwnerId.equals(formData.court.getOwnerId())
                    ? chosenOwnerId
                    : null;
            pendingSave = repository.updateCourt(
                    courtId, details, active ? CourtStatus.ACTIVE : CourtStatus.INACTIVE, newOwnerId, callback);
        }
    }

    /**
     * The owner picker's entries: every assignable owner, and when editing a court whose owner is no
     * longer assignable (for example they lost the CourtOwner role), a first entry that keeps them.
     */
    @NonNull
    static List<OwnerOption> ownerOptions(@NonNull List<CourtOwner> owners, @Nullable String currentOwnerId) {
        List<OwnerOption> options = new ArrayList<>(owners.size() + 1);
        boolean currentListed = false;
        for (CourtOwner owner : owners) {
            currentListed |= owner.getId().equals(currentOwnerId);
            options.add(new OwnerOption(owner.getId(),
                    UiText.of(R.string.manage_owner_option, owner.getDisplayName(), owner.getEmail())));
        }
        if (currentOwnerId != null && !currentListed) {
            options.add(0, new OwnerOption(null, UiText.of(R.string.manage_owner_keep_current)));
        }
        return Collections.unmodifiableList(options);
    }

    @Override
    protected void onCleared() {
        cancel(pendingCourt);
        cancel(pendingOwners);
        cancel(pendingSave);
    }

    private void load() {
        failed = false;
        courtLoaded = isCreating();
        ownersLoaded = !admin;
        loadedOwners = Collections.emptyList();
        data.setValue(UiState.loading());

        if (!isCreating()) {
            pendingCourt = repository.getCourt(courtId, new ResultCallback<ManagedCourt>() {
                @Override
                public void onSuccess(ManagedCourt court) {
                    loadedCourt = court;
                    courtLoaded = true;
                    publishIfReady();
                }

                @Override
                public void onError(@NonNull AppError error) {
                    fail(error);
                }
            });
        }
        if (admin) {
            pendingOwners = repository.getCourtOwners(new ResultCallback<List<CourtOwner>>() {
                @Override
                public void onSuccess(List<CourtOwner> owners) {
                    loadedOwners = owners;
                    ownersLoaded = true;
                    publishIfReady();
                }

                @Override
                public void onError(@NonNull AppError error) {
                    fail(error);
                }
            });
        }
        publishIfReady();
    }

    private void publishIfReady() {
        if (failed || !courtLoaded || !ownersLoaded) {
            return;
        }
        ManagedCourt court = isCreating() ? null : loadedCourt;
        String currentOwnerId = court == null ? null : court.getOwnerId();
        List<OwnerOption> options = admin ? ownerOptions(loadedOwners, currentOwnerId) : Collections.emptyList();
        int selected = -1;
        for (int i = 0; i < options.size(); i++) {
            String id = options.get(i).ownerId;
            if (court != null && (id == null || id.equals(currentOwnerId))) {
                selected = i;
                break;
            }
        }
        data.setValue(UiState.success(new FormData(court, options, selected)));
        if (court != null) {
            fillForm.setValue(new Event<>(court));
        }
    }

    private void fail(AppError error) {
        if (failed) {
            return;
        }
        failed = true;
        cancel(pendingCourt);
        cancel(pendingOwners);
        data.setValue(UiState.error(error));
    }

    @Nullable
    private FormData currentData() {
        UiState<FormData> current = data.getValue();
        return current == null ? null : current.getData();
    }

    private FormState currentForm() {
        FormState value = form.getValue();
        return value == null ? FormState.idle() : value;
    }

    private static void cancel(Cancellable cancellable) {
        if (cancellable != null) {
            cancellable.cancel();
        }
    }
}
