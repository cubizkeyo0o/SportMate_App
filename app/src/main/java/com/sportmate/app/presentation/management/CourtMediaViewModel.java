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
import com.sportmate.app.domain.model.CourtMedia;
import com.sportmate.app.domain.model.ManagedCourtUnit;
import com.sportmate.app.domain.model.PhotoSource;
import com.sportmate.app.domain.repository.CourtManagementRepository;
import com.sportmate.app.domain.repository.CourtMediaRepository;
import com.sportmate.app.presentation.common.Event;
import com.sportmate.app.presentation.common.UiState;
import com.sportmate.app.presentation.common.UiText;

import java.util.Collections;
import java.util.List;

import javax.inject.Inject;

import dagger.hilt.android.lifecycle.HiltViewModel;

/**
 * Photos and YouTube videos of one managed venue and of its courts. After every change the list is
 * reloaded, so the order shown is the backend's; a failed change is reported with the backend's reason
 * (wrong file type, too large, not a YouTube link, over the limit).
 */
@HiltViewModel
public final class CourtMediaViewModel extends ViewModel {
    /** Navigation argument: the venue. */
    public static final String ARG_COURT_ID = "courtId";
    /** Navigation argument: the venue's name, shown as the subtitle. */
    public static final String ARG_COURT_NAME = "courtName";
    /** As the backend allows. */
    public static final int MAX_CAPTION_LENGTH = 200;
    public static final long MAX_PHOTO_BYTES = 5L * 1024 * 1024;

    private final CourtMediaRepository repository;
    private final CourtManagementRepository managementRepository;
    private final String courtId;
    private final MutableLiveData<UiState<List<CourtMedia>>> media = new MutableLiveData<>();
    private final MutableLiveData<List<ManagedCourtUnit>> courtUnits =
            new MutableLiveData<>(Collections.emptyList());
    private final MutableLiveData<Boolean> busy = new MutableLiveData<>(false);
    private final MutableLiveData<Event<UiText>> message = new MutableLiveData<>();
    private Cancellable pendingMedia;
    private Cancellable pendingUnits;
    private Cancellable pendingChange;

    @Inject
    public CourtMediaViewModel(
            CourtMediaRepository repository,
            CourtManagementRepository managementRepository,
            SavedStateHandle savedStateHandle) {
        this.repository = repository;
        this.managementRepository = managementRepository;
        this.courtId = savedStateHandle.get(ARG_COURT_ID);
        loadMedia(true);
        loadCourtUnits();
    }

    /** The venue's media first, then each court's, each in display order. */
    public LiveData<UiState<List<CourtMedia>>> getMedia() {
        return media;
    }

    /** The venue's courts, to name what each item shows and to choose where a new one goes. */
    public LiveData<List<ManagedCourtUnit>> getCourtUnits() {
        return courtUnits;
    }

    /** Whether a change is in flight; changes are not started while one is. */
    public LiveData<Boolean> getBusy() {
        return busy;
    }

    public LiveData<Event<UiText>> getMessage() {
        return message;
    }

    public void retry() {
        UiState<List<CourtMedia>> state = media.getValue();
        if (state != null && state.getStatus() == UiState.Status.ERROR) {
            loadMedia(true);
        }
        loadCourtUnits();
    }

    /** {@code courtUnitId} null for a photo of the venue itself. */
    public void uploadPhoto(@Nullable String courtUnitId, @Nullable String caption, @NonNull PhotoSource photo) {
        if (startChange()) {
            pendingChange = repository.uploadPhoto(courtId, courtUnitId, clean(caption), photo,
                    new Change<>(R.string.media_photo_added));
        }
    }

    /** Reports a photo the picker says is too large without sending it. */
    public void rejectTooLargePhoto() {
        message.setValue(new Event<>(UiText.of(R.string.media_photo_too_large)));
    }

    public void addVideo(@Nullable String courtUnitId, @Nullable String url, @Nullable String caption) {
        String link = url == null ? "" : url.trim();
        if (link.isEmpty()) {
            message.setValue(new Event<>(UiText.of(R.string.media_video_link_required)));
            return;
        }
        if (startChange()) {
            pendingChange = repository.addVideo(courtId, courtUnitId, link, clean(caption),
                    new Change<>(R.string.media_video_added));
        }
    }

    /** Shows the item first; the venue's first photo is its cover in the court list. */
    public void moveFirst(@NonNull String mediaId) {
        if (startChange()) {
            pendingChange = repository.moveFirst(courtId, mediaId, new Change<>(R.string.media_moved_first));
        }
    }

    public void delete(@NonNull String mediaId) {
        if (startChange()) {
            pendingChange = repository.delete(courtId, mediaId, new Change<>(R.string.media_deleted));
        }
    }

    @Override
    protected void onCleared() {
        cancel(pendingMedia);
        cancel(pendingUnits);
        cancel(pendingChange);
    }

    private void loadMedia(boolean showLoading) {
        cancel(pendingMedia);
        if (courtId == null) {
            media.setValue(UiState.error(AppError.of(AppError.Kind.NOT_FOUND)));
            return;
        }
        if (showLoading) {
            media.setValue(UiState.loading());
        }
        pendingMedia = repository.getMedia(courtId, new ResultCallback<List<CourtMedia>>() {
            @Override
            public void onSuccess(List<CourtMedia> result) {
                media.setValue(UiState.success(result));
            }

            @Override
            public void onError(@NonNull AppError error) {
                if (showLoading) {
                    media.setValue(UiState.error(error));
                }
            }
        });
    }

    private void loadCourtUnits() {
        cancel(pendingUnits);
        if (courtId == null) {
            return;
        }
        pendingUnits = managementRepository.getCourtUnits(courtId, new ResultCallback<List<ManagedCourtUnit>>() {
            @Override
            public void onSuccess(List<ManagedCourtUnit> result) {
                courtUnits.setValue(result);
            }

            @Override
            public void onError(@NonNull AppError error) {
                // Media can still be managed for the venue itself; courts show by a generic name.
            }
        });
    }

    private boolean startChange() {
        if (Boolean.TRUE.equals(busy.getValue()) || courtId == null) {
            return false;
        }
        busy.setValue(true);
        return true;
    }

    @Nullable
    private static String clean(@Nullable String caption) {
        if (caption == null) {
            return null;
        }
        String trimmed = caption.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private static void cancel(Cancellable cancellable) {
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
            loadMedia(false);
        }

        @Override
        public void onError(@NonNull AppError error) {
            busy.setValue(false);
            message.setValue(new Event<>(ManagementMessages.forError(error)));
            loadMedia(false);
        }
    }
}
