package com.sportmate.app.domain.model;

import androidx.annotation.NonNull;

import java.util.List;

/** One court unit's slots for the day; empty when the venue has no operating hours that day. */
public final class CourtUnitSlots {
    private final String courtUnitId;
    private final String name;
    private final String currency;
    private final List<Slot> slots;

    public CourtUnitSlots(
            @NonNull String courtUnitId,
            @NonNull String name,
            @NonNull String currency,
            @NonNull List<Slot> slots) {
        this.courtUnitId = courtUnitId;
        this.name = name;
        this.currency = currency;
        this.slots = slots;
    }

    /** What is booked: sent as {@code court_unit_id}. */
    @NonNull
    public String getCourtUnitId() {
        return courtUnitId;
    }

    /** E.g. {@code "Court 1"}. */
    @NonNull
    public String getName() {
        return name;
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
