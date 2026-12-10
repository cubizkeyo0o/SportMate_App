package com.sportmate.app.data.remote.dto;

import com.google.gson.annotations.SerializedName;

import java.math.BigDecimal;

/**
 * Backend {@code CourtSportResponse}. {@code sport.is_active} is the sport's own state;
 * {@code is_active} is whether this court currently offers it.
 */
public final class ManagedCourtSportResponseDto {
    @SerializedName("sport")
    public SportSummaryResponseDto sport;
    @SerializedName("price_per_hour")
    public BigDecimal pricePerHour;
    @SerializedName("currency")
    public String currency;
    @SerializedName("is_active")
    public Boolean isActive;
}
