package com.sportmate.app.data.remote.dto;

import com.google.gson.annotations.SerializedName;

import java.math.BigDecimal;
import java.util.List;

/** Backend {@code CourtAvailabilityResponse}: the slot grid of one venue for one sport on one day. */
public final class CourtAvailabilityResponseDto {
    /** {@code "yyyy-MM-dd"}. */
    @SerializedName("date")
    public String date;
    @SerializedName("court")
    public DiscoveredCourtResponseDto court;
    @SerializedName("sport")
    public SportResponseDto sport;
    @SerializedName("slot_minutes")
    public Integer slotMinutes;
    @SerializedName("units")
    public List<CourtUnitSlots> units;

    /** Backend {@code CourtUnitSlotsResponse}. */
    public static final class CourtUnitSlots {
        @SerializedName("court_unit_id")
        public String courtUnitId;
        @SerializedName("name")
        public String name;
        @SerializedName("currency")
        public String currency;
        @SerializedName("slots")
        public List<SlotDto> slots;
    }

    /** Backend {@code SlotResponse}. */
    public static final class SlotDto {
        @SerializedName("starts_at")
        public String startsAt;
        @SerializedName("ends_at")
        public String endsAt;
        @SerializedName("starts_at_utc")
        public String startsAtUtc;
        @SerializedName("ends_at_utc")
        public String endsAtUtc;
        /** {@code free}, {@code booked} or {@code unavailable}. */
        @SerializedName("status")
        public String status;
        @SerializedName("price_per_hour")
        public BigDecimal pricePerHour;
    }
}
