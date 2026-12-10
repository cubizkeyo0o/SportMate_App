package com.sportmate.app.data.remote.dto;

import com.google.gson.annotations.SerializedName;

import java.math.BigDecimal;

/**
 * Backend {@code PricePeriodResponse} (management, with an id) and {@code DiscoveredPricePeriodResponse}
 * (discovery, without one). Times are court-local {@code "HH:mm"}.
 */
public final class PricePeriodResponseDto {
    @SerializedName("id")
    public String id;
    /** 0 = Sunday ... 6 = Saturday. */
    @SerializedName("day_of_week")
    public Integer dayOfWeek;
    @SerializedName("starts_at")
    public String startsAt;
    @SerializedName("ends_at")
    public String endsAt;
    @SerializedName("price_per_hour")
    public BigDecimal pricePerHour;
}
