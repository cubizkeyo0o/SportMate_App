package com.sportmate.app.domain.model;

import androidx.annotation.NonNull;

import java.util.List;

/** One court's slots for the day; empty when it has no operating hours that day. */
public final class CourtSlots {
    private final Court court;
    private final String courtSportId;
    private final String currency;
    private final List<Slot> slots;

    public CourtSlots(
            @NonNull Court court,
            @NonNull String courtSportId,
            @NonNull String currency,
            @NonNull List<Slot> slots) {
        this.court = court;
        this.courtSportId = courtSportId;
        this.currency = currency;
        this.slots = slots;
    }

    @NonNull
    public Court getCourt() {
        return court;
    }

    /** What is booked: sent as {@code court_sport_id}. */
    @NonNull
    public String getCourtSportId() {
        return courtSportId;
    }

    @NonNull
    public String getCurrency() {
        return currency;
    }

    /** Consecutive slots in time order. */
    @NonNull
    public List<Slot> getSlots() {
        return slots;
    }
}
