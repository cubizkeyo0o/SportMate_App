package com.sportmate.app.data.remote.dto;

import com.google.gson.annotations.SerializedName;

import java.math.BigDecimal;

/**
 * Backend {@code AddCourtSportRequest} (with {@code sport_id}) and {@code UpdateCourtSportRequest}
 * (with {@code is_active}). Null fields are not sent.
 */
public final class CourtSportRequestDto {
    @SerializedName("sport_id")
    public final String sportId;
    @SerializedName("price_per_hour")
    public final BigDecimal pricePerHour;
    @SerializedName("currency")
    public final String currency;
    @SerializedName("is_active")
    public final Boolean isActive;

    public CourtSportRequestDto(String sportId, BigDecimal pricePerHour, String currency, Boolean isActive) {
        this.sportId = sportId;
        this.pricePerHour = pricePerHour;
        this.currency = currency;
        this.isActive = isActive;
    }
}
