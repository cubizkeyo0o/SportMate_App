package com.sportmate.app.data.remote.dto;

import com.google.gson.annotations.SerializedName;

/**
 * Backend {@code CreateBookingRequest}. The court, price and status are decided by the backend.
 * Times are ISO-8601 instants with {@code Z} or an explicit offset, in whole minutes.
 */
public final class CreateBookingRequestDto {
    /** The court unit id from court discovery or the slot grid. */
    @SerializedName("court_unit_id")
    public final String courtUnitId;
    @SerializedName("starts_at")
    public final String startsAt;
    @SerializedName("ends_at")
    public final String endsAt;

    public CreateBookingRequestDto(String courtUnitId, String startsAt, String endsAt) {
        this.courtUnitId = courtUnitId;
        this.startsAt = startsAt;
        this.endsAt = endsAt;
    }
}
