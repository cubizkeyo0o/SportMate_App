package com.sportmate.app.domain.repository;

import androidx.annotation.Nullable;

import com.sportmate.app.domain.common.Cancellable;
import com.sportmate.app.domain.common.ResultCallback;
import com.sportmate.app.domain.model.CourtMedia;
import com.sportmate.app.domain.model.PhotoSource;

import java.util.List;

/**
 * Photos and YouTube videos of a managed venue ({@code courtUnitId} null) or of one of its court units.
 * The backend decides every permission (FORBIDDEN, NOT_FOUND) and the limits (CONFLICT).
 */
public interface CourtMediaRepository {
    /** The venue's media first, then each court unit's, each in display order. */
    Cancellable getMedia(String courtId, ResultCallback<List<CourtMedia>> callback);

    /** VALIDATION when the file is not a JPEG, PNG or WebP photo, or is over 5 MB. */
    Cancellable uploadPhoto(
            String courtId,
            @Nullable String courtUnitId,
            @Nullable String caption,
            PhotoSource photo,
            ResultCallback<CourtMedia> callback);

    /** VALIDATION when the link is not a YouTube video. */
    Cancellable addVideo(
            String courtId,
            @Nullable String courtUnitId,
            String url,
            @Nullable String caption,
            ResultCallback<CourtMedia> callback);

    /** Shows the item first; the venue's first photo is its cover. */
    Cancellable moveFirst(String courtId, String mediaId, ResultCallback<CourtMedia> callback);

    Cancellable delete(String courtId, String mediaId, ResultCallback<Void> callback);
}
