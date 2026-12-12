package com.sportmate.app.data.remote.dto;

import com.google.gson.annotations.SerializedName;

/**
 * Backend {@code MediaResponse}: a photo or YouTube video of a venue, or of one of its court units. An
 * uploaded photo's {@code url} is relative to the API base URL; other URLs are absolute.
 */
public final class MediaResponseDto {
    @SerializedName("id")
    public String id;
    /** Null for a photo or video of the venue itself. */
    @SerializedName("court_unit_id")
    public String courtUnitId;
    /** {@code "image"} or {@code "video"}. */
    @SerializedName("kind")
    public String kind;
    @SerializedName("url")
    public String url;
    /** A video's preview image; null for a photo. */
    @SerializedName("thumbnail_url")
    public String thumbnailUrl;
    @SerializedName("caption")
    public String caption;
    /** Who took the photo, for photos under a free licence. */
    @SerializedName("credit")
    public String credit;
    @SerializedName("sort_order")
    public Integer sortOrder;
}
