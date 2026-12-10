package com.sportmate.app.domain.model;

import androidx.annotation.NonNull;

import java.util.List;

/**
 * The booking grid of one venue: each of its court units for {@link #getSport()} with its slots on
 * {@link #getDate()}.
 */
public final class CourtAvailability {
    private final String date;
    private final Court court;
    private final Sport sport;
    private final int slotMinutes;
    private final List<CourtUnitSlots> units;

    public CourtAvailability(
            @NonNull String date,
            @NonNull Court court,
            @NonNull Sport sport,
            int slotMinutes,
            @NonNull List<CourtUnitSlots> units) {
        this.date = date;
        this.court = court;
        this.sport = sport;
        this.slotMinutes = slotMinutes;
        this.units = units;
    }

    /** {@code "yyyy-MM-dd"} in the venue's local time. */
    @NonNull
    public String getDate() {
        return date;
    }

    /** The venue. */
    @NonNull
    public Court getCourt() {
        return court;
    }

    @NonNull
    public Sport getSport() {
        return sport;
    }

    public int getSlotMinutes() {
        return slotMinutes;
    }

    /** Ordered by name. */
    @NonNull
    public List<CourtUnitSlots> getUnits() {
        return units;
    }
}
