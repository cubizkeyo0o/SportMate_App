package com.sportmate.app.data.remote.dto;

import com.google.gson.annotations.SerializedName;

/** Backend {@code OperatingHourResponse}: one weekly period with its id, in court-local time. */
public final class ManagedOperatingHourResponseDto {
    @SerializedName("id")
    public String id;
    /** 0 = Sunday ... 6 = Saturday. */
    @SerializedName("day_of_week")
    public Integer dayOfWeek;
    /** {@code "HH:mm"}. */
    @SerializedName("opens_at")
    public String opensAt;
    /** {@code "HH:mm"}. */
    @SerializedName("closes_at")
    public String closesAt;
}
