package com.sportmate.app.presentation.playrequest;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.SavedStateHandle;
import androidx.lifecycle.ViewModel;

import com.sportmate.app.R;
import com.sportmate.app.data.remote.mapper.DtoMapper;
import com.sportmate.app.domain.common.AppError;
import com.sportmate.app.domain.common.Cancellable;
import com.sportmate.app.domain.common.ResultCallback;
import com.sportmate.app.domain.model.PlayRequest;
import com.sportmate.app.domain.model.PlayRequestStatus;
import com.sportmate.app.domain.model.SkillLevel;
import com.sportmate.app.domain.model.Sport;
import com.sportmate.app.domain.model.UserSportProfile;
import com.sportmate.app.domain.repository.PlayRequestRepository;
import com.sportmate.app.domain.repository.UserSportProfileRepository;
import com.sportmate.app.presentation.common.ErrorMessages;
import com.sportmate.app.presentation.common.Event;
import com.sportmate.app.presentation.common.UiState;
import com.sportmate.app.presentation.common.UiText;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import javax.inject.Inject;

import dagger.hilt.android.lifecycle.HiltViewModel;

/**
 * Editing a play request by its host (business rules 12.3). The backend replaces every editable
 * field on each update, so this ViewModel always sends the full set of values. Once anyone has
 * asked to join (a participant record in any status), the matching details are sent exactly as the
 * backend has them and only the description and location name come from the form.
 */
@HiltViewModel
public final class EditPlayRequestViewModel extends ViewModel {
    /** Navigation argument: the request to edit. */
    public static final String ARG_REQUEST_ID = "playRequestId";

    private static final int TITLE_MAX_LENGTH = 150;
    private static final int SPOTS_MAX = 255;
    private static final int COORDINATE_MAX_DECIMALS = 6;

    /** The request as the backend has it and the sports the host may choose. */
    public static final class Options {
        public final PlayRequest request;
        /** The request's sport first, then the host's other active sports. */
        public final List<Sport> sports;
        /** Whether the matching details can no longer be changed. */
        public final boolean matchingLocked;

        Options(PlayRequest request, List<Sport> sports, boolean matchingLocked) {
            this.request = request;
            this.sports = Collections.unmodifiableList(new ArrayList<>(sports));
            this.matchingLocked = matchingLocked;
        }
    }

    /** The form as typed. Text is trimmed here; empty optional text means no value. */
    public static final class Input {
        public String sportId;
        public String title = "";
        public String description = "";
        public long startsAtUtcMillis;
        public long endsAtUtcMillis;
        public String spots = "";
        public String latitude = "";
        public String longitude = "";
        @Nullable public SkillLevel minSkillLevel;
        @Nullable public SkillLevel maxSkillLevel;
        public String locationName = "";
    }

    private final PlayRequestRepository requests;
    private final UserSportProfileRepository profiles;
    @Nullable private final String requestId;
    private final MutableLiveData<UiState<Options>> options = new MutableLiveData<>();
    private final MutableLiveData<UiText> error = new MutableLiveData<>();
    private final MutableLiveData<Boolean> saving = new MutableLiveData<>(false);
    private final MutableLiveData<Event<PlayRequest>> saved = new MutableLiveData<>();
    @Nullable private Cancellable pendingRequest;
    @Nullable private Cancellable pendingProfiles;
    @Nullable private Cancellable pendingSave;

    @Inject
    public EditPlayRequestViewModel(
            PlayRequestRepository requests,
            UserSportProfileRepository profiles,
            SavedStateHandle savedStateHandle) {
        this.requests = requests;
        this.profiles = profiles;
        this.requestId = savedStateHandle.get(ARG_REQUEST_ID);
        load();
    }

    /** Only the host may edit, and only while the request is Open or Full. */
    public static boolean canEdit(@NonNull PlayRequest request) {
        return request.isHost()
                && (request.getStatus() == PlayRequestStatus.OPEN || request.getStatus() == PlayRequestStatus.FULL);
    }

    /** Any participant record, including pending, rejected and withdrawn ones, locks the matching details. */
    public static boolean isMatchingLocked(@NonNull PlayRequest request) {
        return !request.getParticipants().isEmpty();
    }

    /** Decimal degrees as typed by a person, without exponent or trailing zeros. */
    @NonNull
    public static String coordinateText(@Nullable Double value) {
        return value == null ? "" : BigDecimal.valueOf(value).stripTrailingZeros().toPlainString();
    }

    public LiveData<UiState<Options>> getOptions() {
        return options;
    }

    /** Why the form cannot be saved, or null. */
    public LiveData<UiText> getError() {
        return error;
    }

    public LiveData<Boolean> getSaving() {
        return saving;
    }

    /** Fires once with the updated request. */
    public LiveData<Event<PlayRequest>> getSaved() {
        return saved;
    }

    public void retry() {
        UiState<Options> current = options.getValue();
        if (current != null && current.getStatus() == UiState.Status.ERROR) {
            load();
        }
    }

    public void save(@NonNull Input input) {
        UiState<Options> state = options.getValue();
        if (state == null || state.getStatus() != UiState.Status.SUCCESS || state.getData() == null
                || Boolean.TRUE.equals(saving.getValue()) || !canEdit(state.getData().request)) {
            return;
        }
        Options loaded = state.getData();
        PlayRequest original = loaded.request;
        String description = nullable(input.description);
        String locationName = nullable(input.locationName);
        if (loaded.matchingLocked) {
            submit(original.getSportId(), original.getTitle(), description, original.getStartsAtUtcMillis(),
                    original.getEndsAtUtcMillis(), original.getSpotsNeeded(), original.getLatitude(),
                    original.getLongitude(), original.getMinSkillLevel(), original.getMaxSkillLevel(), locationName);
            return;
        }

        String title = trim(input.title);
        Integer spots = parseSpots(input.spots);
        BigDecimal latitude = parseCoordinate(input.latitude, 90);
        BigDecimal longitude = parseCoordinate(input.longitude, 180);
        SkillLevel min = input.minSkillLevel;
        SkillLevel max = input.maxSkillLevel;
        if (title.isEmpty() || title.length() > TITLE_MAX_LENGTH || spots == null
                || latitude == null || longitude == null || !offered(loaded.sports, input.sportId)
                || (min != null && max != null && min.ordinal() > max.ordinal())) {
            error.setValue(UiText.of(R.string.play_create_validation));
            return;
        }
        if (input.endsAtUtcMillis <= input.startsAtUtcMillis) {
            error.setValue(UiText.of(R.string.play_end_after_start));
            return;
        }

        boolean latitudeChanged = latitude.compareTo(BigDecimal.valueOf(original.getLatitude())) != 0;
        boolean longitudeChanged = longitude.compareTo(BigDecimal.valueOf(original.getLongitude())) != 0;
        boolean matchingChanged = !input.sportId.equals(original.getSportId())
                || !title.equals(original.getTitle())
                || input.startsAtUtcMillis != original.getStartsAtUtcMillis()
                || input.endsAtUtcMillis != original.getEndsAtUtcMillis()
                || spots != original.getSpotsNeeded()
                || latitudeChanged
                || longitudeChanged
                || min != original.getMinSkillLevel()
                || max != original.getMaxSkillLevel();
        // The start must be in the future only when matching details change (the backend's rule).
        if (matchingChanged && input.startsAtUtcMillis <= System.currentTimeMillis()) {
            error.setValue(UiText.of(R.string.play_start_in_future));
            return;
        }

        // Unchanged coordinates are sent as received so they compare equal on the backend.
        submit(input.sportId, title, description, input.startsAtUtcMillis, input.endsAtUtcMillis, spots,
                latitudeChanged ? latitude.doubleValue() : original.getLatitude(),
                longitudeChanged ? longitude.doubleValue() : original.getLongitude(),
                min, max, locationName);
    }

    @Override
    protected void onCleared() {
        cancel(pendingRequest);
        cancel(pendingProfiles);
        cancel(pendingSave);
    }

    private void submit(
            String sportId, String title, @Nullable String description, long start, long end, int spots,
            @Nullable Double latitude, @Nullable Double longitude, @Nullable SkillLevel min, @Nullable SkillLevel max,
            @Nullable String locationName) {
        if (requestId == null || latitude == null || longitude == null) {
            return;
        }
        error.setValue(null);
        saving.setValue(true);
        pendingSave = requests.update(requestId, sportId, title, description, start, end, spots,
                latitude, longitude,
                min == null ? null : DtoMapper.toApiValue(min),
                max == null ? null : DtoMapper.toApiValue(max),
                locationName,
                new ResultCallback<PlayRequest>() {
                    @Override
                    public void onSuccess(PlayRequest result) {
                        saving.setValue(false);
                        saved.setValue(new Event<>(result));
                    }

                    @Override
                    public void onError(@NonNull AppError failure) {
                        saving.setValue(false);
                        error.setValue(ErrorMessages.toUiText(failure));
                        // Someone may have asked to join, or the request changed status, since it was
                        // loaded; reload so the form shows what can still be edited.
                        if (failure.getKind() == AppError.Kind.CONFLICT) {
                            load();
                        }
                    }
                });
    }

    private void load() {
        cancel(pendingRequest);
        cancel(pendingProfiles);
        if (requestId == null) {
            options.setValue(UiState.error(AppError.of(AppError.Kind.NOT_FOUND)));
            return;
        }
        options.setValue(UiState.loading());
        pendingRequest = requests.get(requestId, new ResultCallback<PlayRequest>() {
            @Override
            public void onSuccess(PlayRequest result) {
                onRequestLoaded(result);
            }

            @Override
            public void onError(@NonNull AppError failure) {
                options.setValue(UiState.error(failure));
            }
        });
    }

    private void onRequestLoaded(PlayRequest request) {
        if (!request.isHost()) {
            // The backend hides other hosts' requests from editing in the same way.
            options.setValue(UiState.error(AppError.of(AppError.Kind.NOT_FOUND)));
            return;
        }
        if (!canEdit(request)) {
            error.setValue(UiText.of(R.string.play_edit_not_editable));
        }
        Sport current = new Sport(request.getSportId(), request.getSportName(), request.getSportSlug());
        if (!canEdit(request) || isMatchingLocked(request)) {
            // The sport cannot change, so the host's profiles are not needed.
            options.setValue(UiState.success(new Options(request, Collections.singletonList(current),
                    isMatchingLocked(request))));
            return;
        }
        pendingProfiles = profiles.getSportProfiles(new ResultCallback<List<UserSportProfile>>() {
            @Override
            public void onSuccess(List<UserSportProfile> result) {
                List<Sport> sports = new ArrayList<>();
                sports.add(current);
                for (UserSportProfile profile : result) {
                    // Like creating a request, moving it needs an active sport in the host's profile.
                    if (profile.isSportActive() && !profile.getSport().getId().equals(current.getId())) {
                        sports.add(profile.getSport());
                    }
                }
                options.setValue(UiState.success(new Options(request, sports, false)));
            }

            @Override
            public void onError(@NonNull AppError failure) {
                options.setValue(UiState.error(failure));
            }
        });
    }

    private static boolean offered(List<Sport> sports, @Nullable String sportId) {
        if (sportId == null) {
            return false;
        }
        for (Sport sport : sports) {
            if (sport.getId().equals(sportId)) {
                return true;
            }
        }
        return false;
    }

    @Nullable
    private static Integer parseSpots(String value) {
        try {
            int spots = Integer.parseInt(trim(value));
            return spots >= 1 && spots <= SPOTS_MAX ? spots : null;
        } catch (NumberFormatException exception) {
            return null;
        }
    }

    @Nullable
    private static BigDecimal parseCoordinate(String value, int limit) {
        try {
            BigDecimal coordinate = new BigDecimal(trim(value));
            return coordinate.abs().compareTo(BigDecimal.valueOf(limit)) <= 0
                    && coordinate.stripTrailingZeros().scale() <= COORDINATE_MAX_DECIMALS
                    ? coordinate : null;
        } catch (NumberFormatException exception) {
            return null;
        }
    }

    @Nullable
    private static String nullable(@Nullable String value) {
        String trimmed = trim(value);
        return trimmed.isEmpty() ? null : trimmed;
    }

    private static String trim(@Nullable String value) {
        return value == null ? "" : value.trim();
    }

    private static void cancel(@Nullable Cancellable cancellable) {
        if (cancellable != null) {
            cancellable.cancel();
        }
    }
}
