package com.sportmate.app.domain.model;

import androidx.annotation.NonNull;

/** A booking to create: one court unit between two instants. */
public final class NewBooking {
    @NonNull
    private final String courtUnitId;
    private final long startsAtUtcMillis;
    private final long endsAtUtcMillis;

    public NewBooking(@NonNull String courtUnitId, long startsAtUtcMillis, long endsAtUtcMillis) {
        this.courtUnitId = courtUnitId;
        this.startsAtUtcMillis = startsAtUtcMillis;
        this.endsAtUtcMillis = endsAtUtcMillis;
    }

    @NonNull
    public String getCourtUnitId() {
        return courtUnitId;
    }

    public long getStartsAtUtcMillis() {
        return startsAtUtcMillis;
    }

    public long getEndsAtUtcMillis() {
        return endsAtUtcMillis;
    }
}
