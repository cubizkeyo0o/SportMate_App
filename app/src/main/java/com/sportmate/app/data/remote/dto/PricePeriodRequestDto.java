package com.sportmate.app.data.remote.dto;

import com.google.gson.annotations.SerializedName;

import java.math.BigDecimal;

/** Backend {@code PricePeriodRequest}, used to add a price period and to replace one. */
public final class PricePeriodRequestDto {
    @SerializedName("day_of_week")
    public final int dayOfWeek;
    @SerializedName("starts_at")
    public final String startsAt;
    @SerializedName("ends_at")
    public final String endsAt;
    @SerializedName("price_per_hour")
    public final BigDecimal pricePerHour;

    public PricePeriodRequestDto(int dayOfWeek, String startsAt, String endsAt, BigDecimal pricePerHour) {
        this.dayOfWeek = dayOfWeek;
        this.startsAt = startsAt;
        this.endsAt = endsAt;
        this.pricePerHour = pricePerHour;
    }
}
