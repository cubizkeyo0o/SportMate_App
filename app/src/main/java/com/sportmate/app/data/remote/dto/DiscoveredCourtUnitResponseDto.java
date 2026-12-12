package com.sportmate.app.data.remote.dto;

import com.google.gson.annotations.SerializedName;

import java.math.BigDecimal;
import java.util.List;

/** Backend {@code DiscoveredCourtUnitResponse}: a bookable court unit of a venue, with its hourly price. */
public final class DiscoveredCourtUnitResponseDto {
    /** The court unit id, sent as {@code court_unit_id} when creating a booking. */
    @SerializedName("id")
    public String id;
    /** Named by the venue, e.g. {@code "Court 1"}. */
    @SerializedName("name")
    public String name;
    @SerializedName("sport")
    public SportResponseDto sport;
    /** Decimal, parsed exactly. */
    @SerializedName("price_per_hour")
    public BigDecimal pricePerHour;
    /** ISO 4217 code, uppercase. */
    @SerializedName("currency")
    public String currency;
    /** Weekly prices overriding {@link #pricePerHour}. */
    @SerializedName("price_periods")
    public List<PricePeriodResponseDto> pricePeriods;
    /** Photos and videos of this court unit, in display order. */
    @SerializedName("media")
    public List<MediaResponseDto> media;
}
