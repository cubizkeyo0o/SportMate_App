package com.sportmate.app.data.remote.dto;

import com.google.gson.annotations.SerializedName;

/** Backend {@code OperatingHourRequest}, used to add a period and to replace one. */
public final class OperatingHourRequestDto {
    @SerializedName("day_of_week")
    public final int dayOfWeek;
    @SerializedName("opens_at")
    public final String opensAt;
    @SerializedName("closes_at")
    public final String closesAt;

    public OperatingHourRequestDto(int dayOfWeek, String opensAt, String closesAt) {
        this.dayOfWeek = dayOfWeek;
        this.opensAt = opensAt;
        this.closesAt = closesAt;
    }
}
