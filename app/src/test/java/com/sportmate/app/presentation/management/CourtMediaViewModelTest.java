package com.sportmate.app.presentation.management;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.arch.core.executor.testing.InstantTaskExecutorRule;
import androidx.lifecycle.SavedStateHandle;

import com.sportmate.app.R;
import com.sportmate.app.domain.common.AppError;
import com.sportmate.app.domain.common.Cancellable;
import com.sportmate.app.domain.common.ResultCallback;
import com.sportmate.app.domain.model.CourtMedia;
import com.sportmate.app.domain.model.MediaKind;
import com.sportmate.app.domain.model.PhotoSource;
import com.sportmate.app.domain.repository.CourtMediaRepository;
import com.sportmate.app.presentation.common.UiState;
import com.sportmate.app.presentation.common.UiText;
import com.sportmate.app.testutil.ControllableCourtManagementRepository;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;

import java.io.OutputStream;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class CourtMediaViewModelTest {
    private static final String COURT_ID = ControllableCourtManagementRepository.COURT_ID;

    @Rule
    public InstantTaskExecutorRule instantTaskExecutorRule = new InstantTaskExecutorRule();

    private final Media media = new Media();
    private final ControllableCourtManagementRepository management = new ControllableCourtManagementRepository();
    private CourtMediaViewModel viewModel;

    @Before
    public void setUp() {
        SavedStateHandle handle = new SavedStateHandle();
        handle.set(CourtMediaViewModel.ARG_COURT_ID, COURT_ID);
        viewModel = new CourtMediaViewModel(media, management, handle);
    }

    @Test
    public void mediaAndCourtsLoadAndAFailedListCanBeRetried() {
        assertEquals(1, media.listCalls);
        assertEquals(1, management.sportsCalls);
        assertEquals(UiState.Status.LOADING, viewModel.getMedia().getValue().getStatus());

        media.listCallback.onError(AppError.of(AppError.Kind.NETWORK));
        assertEquals(UiState.Status.ERROR, viewModel.getMedia().getValue().getStatus());

        viewModel.retry();
        assertEquals(2, media.listCalls);
        List<CourtMedia> items = Collections.singletonList(photo());
        media.listCallback.onSuccess(items);
        assertSame(items, viewModel.getMedia().getValue().getData());
    }

    @Test
    public void photoUploadSendsTheCourtAndTrimmedCaptionThenReloads() {
        media.listCallback.onSuccess(Collections.emptyList());
        PhotoSource photo = new NoPhoto();

        viewModel.uploadPhoto("u-1", "  Court 1  ", photo);

        assertTrue(viewModel.getBusy().getValue());
        assertEquals("u-1", media.last.get("courtUnitId"));
        assertEquals("Court 1", media.last.get("caption"));
        assertSame(photo, media.lastPhoto);

        media.changeCallback.onSuccess(photo());
        assertFalse(viewModel.getBusy().getValue());
        assertEquals(R.string.media_photo_added, message().getResId());
        assertEquals(2, media.listCalls);
        // The reload keeps the list on screen.
        assertEquals(UiState.Status.SUCCESS, viewModel.getMedia().getValue().getStatus());
    }

    @Test
    public void blankCaptionIsSentAsNone() {
        viewModel.uploadPhoto(null, "   ", new NoPhoto());

        assertNull(media.last.get("courtUnitId"));
        assertNull(media.last.get("caption"));
    }

    @Test
    public void aSecondChangeWaitsForTheFirst() {
        viewModel.moveFirst("m-1");
        viewModel.delete("m-2");

        assertEquals(1, media.changeCalls);
        assertEquals("m-1", media.last.get("mediaId"));
    }

    @Test
    public void videoNeedsALinkAndReportsTheBackendReason() {
        viewModel.addVideo(null, "  ", "Tour");
        assertEquals(0, media.changeCalls);
        assertEquals(R.string.media_video_link_required, message().getResId());

        viewModel.addVideo(null, " https://vimeo.com/1 ", null);
        assertEquals("https://vimeo.com/1", media.last.get("url"));
        Map<String, List<String>> errors = new HashMap<>();
        errors.put("url", Collections.singletonList("Enter a YouTube video link."));
        media.changeCallback.onError(new AppError(AppError.Kind.VALIDATION, 400, "Invalid", errors));

        assertFalse(viewModel.getBusy().getValue());
        assertEquals("Enter a YouTube video link.", message().getText());
    }

    @Test
    public void tooLargePhotoIsReportedWithoutUploading() {
        viewModel.rejectTooLargePhoto();

        assertEquals(0, media.changeCalls);
        assertEquals(R.string.media_photo_too_large, message().getResId());
    }

    @Test
    public void clearingCancelsWhatIsInFlight() {
        viewModel.delete("m-1");
        viewModel.onCleared();

        assertEquals(2, media.cancelled);
        assertEquals(1, management.cancelled);
    }

    private UiText message() {
        return viewModel.getMessage().getValue().getContentIfNotHandled();
    }

    private static CourtMedia photo() {
        return new CourtMedia("m-1", null, MediaKind.IMAGE, "/api/v1/media/a.jpg", null, null, null);
    }

    private static final class NoPhoto implements PhotoSource {
        @NonNull
        @Override
        public String getContentType() {
            return "image/jpeg";
        }

        @Override
        public void writeTo(@NonNull OutputStream out) {
        }
    }

    /** Records calls and keeps each callback so a test can complete it. */
    private static final class Media implements CourtMediaRepository {
        int listCalls;
        int changeCalls;
        int cancelled;
        final Map<String, String> last = new HashMap<>();
        PhotoSource lastPhoto;
        ResultCallback<List<CourtMedia>> listCallback;
        ResultCallback<CourtMedia> changeCallback;
        ResultCallback<Void> deleteCallback;

        @Override
        public Cancellable getMedia(String courtId, ResultCallback<List<CourtMedia>> callback) {
            listCalls++;
            last.put("courtId", courtId);
            listCallback = callback;
            return () -> cancelled++;
        }

        @Override
        public Cancellable uploadPhoto(String courtId, @Nullable String courtUnitId, @Nullable String caption,
                PhotoSource photo, ResultCallback<CourtMedia> callback) {
            changeCalls++;
            last.put("courtUnitId", courtUnitId);
            last.put("caption", caption);
            lastPhoto = photo;
            changeCallback = callback;
            return () -> cancelled++;
        }

        @Override
        public Cancellable addVideo(String courtId, @Nullable String courtUnitId, String url, @Nullable String caption,
                ResultCallback<CourtMedia> callback) {
            changeCalls++;
            last.put("courtUnitId", courtUnitId);
            last.put("url", url);
            last.put("caption", caption);
            changeCallback = callback;
            return () -> cancelled++;
        }

        @Override
        public Cancellable moveFirst(String courtId, String mediaId, ResultCallback<CourtMedia> callback) {
            changeCalls++;
            last.put("mediaId", mediaId);
            changeCallback = callback;
            return () -> cancelled++;
        }

        @Override
        public Cancellable delete(String courtId, String mediaId, ResultCallback<Void> callback) {
            changeCalls++;
            last.put("mediaId", mediaId);
            deleteCallback = callback;
            return () -> cancelled++;
        }
    }
}
