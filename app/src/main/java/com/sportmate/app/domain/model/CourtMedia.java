package com.sportmate.app.domain.model;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

/**
 * A photo or YouTube video of a venue ({@link #getCourtUnitId()} null) or of one of its court units,
 * so players can see the courts before booking. Media come in display order; the venue's first photo
 * is its cover.
 */
public final class CourtMedia {
    private final String id;
    @Nullable
    private final String courtUnitId;
    private final MediaKind kind;
    private final String url;
    @Nullable
    private final String thumbnailUrl;
    @Nullable
    private final String caption;
    @Nullable
    private final String credit;

    public CourtMedia(
            @NonNull String id,
            @Nullable String courtUnitId,
            @NonNull MediaKind kind,
            @NonNull String url,
            @Nullable String thumbnailUrl,
            @Nullable String caption,
            @Nullable String credit) {
        this.id = id;
        this.courtUnitId = courtUnitId;
        this.kind = kind;
        this.url = url;
        this.thumbnailUrl = thumbnailUrl;
        this.caption = caption;
        this.credit = credit;
    }

    @NonNull
    public String getId() {
        return id;
    }

    /** Null when the photo or video shows the venue rather than one court. */
    @Nullable
    public String getCourtUnitId() {
        return courtUnitId;
    }

    @NonNull
    public MediaKind getKind() {
        return kind;
    }

    /**
     * The photo itself, or the YouTube page of a video. An uploaded photo's URL is relative to the API
     * base URL ({@code /api/v1/media/...}).
     */
    @NonNull
    public String getUrl() {
        return url;
    }

    @Nullable
    public String getThumbnailUrl() {
        return thumbnailUrl;
    }

    /** The image to show for this item: the photo itself, or the video's preview image. */
    @Nullable
    public String getPreviewUrl() {
        return kind == MediaKind.VIDEO ? thumbnailUrl : url;
    }

    @Nullable
    public String getCaption() {
        return caption;
    }

    @Nullable
    public String getCredit() {
        return credit;
    }
}
