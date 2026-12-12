package com.sportmate.app.data.remote.dto;

import com.google.gson.annotations.SerializedName;

/** Backend {@code AddVideoRequest}: a YouTube link of the venue, or of one of its court units. */
public final class AddVideoRequestDto {
    @SerializedName("url")
    public final String url;
    @SerializedName("court_unit_id")
    public final String courtUnitId;
    @SerializedName("caption")
    public final String caption;

    public AddVideoRequestDto(String url, String courtUnitId, String caption) {
        this.url = url;
        this.courtUnitId = courtUnitId;
        this.caption = caption;
    }
}
