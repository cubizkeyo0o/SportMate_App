package com.sportmate.app.data.remote.dto;

import com.google.gson.annotations.SerializedName;

import java.math.BigDecimal;

/**
 * Backend {@code AddCourtUnitRequest} (with {@code sport_id}) and {@code UpdateCourtUnitRequest}
 * (with {@code is_active}; the sport cannot change). Null fields are not sent.
 */
public final class CourtUnitRequestDto {
    @SerializedName("name")
    public final String name;
    @SerializedName("sport_id")
    public final String sportId;
    @SerializedName("price_per_hour")
    public final BigDecimal pricePerHour;
    @SerializedName("currency")
    public final String currency;
    @SerializedName("is_active")
    public final Boolean isActive;

    public CourtUnitRequestDto(
            String name, String sportId, BigDecimal pricePerHour, String currency, Boolean isActive) {
        this.name = name;
        this.sportId = sportId;
        this.pricePerHour = pricePerHour;
        this.currency = currency;
        this.isActive = isActive;
    }
}
