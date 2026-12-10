package com.sportmate.app.domain.model;

import androidx.annotation.NonNull;

import java.util.List;

/** The booking grid: every court offering {@link #getSport()} with its slots on {@link #getDate()}. */
public final class CourtAvailability {
    private final String date;
    private final Sport sport;
    private final int slotMinutes;
    private final List<CourtSlots> courts;

    public CourtAvailability(
            @NonNull String date,
            @NonNull Sport sport,
            int slotMinutes,
            @NonNull List<CourtSlots> courts) {
        this.date = date;
        this.sport = sport;
        this.slotMinutes = slotMinutes;
        this.courts = courts;
    }

    /** {@code "yyyy-MM-dd"} in each court's local time. */
    @NonNull
    public String getDate() {
        return date;
    }

    @NonNull
    public Sport getSport() {
        return sport;
    }

    public int getSlotMinutes() {
        return slotMinutes;
    }

    /** Ordered by court name. */
    @NonNull
    public List<CourtSlots> getCourts() {
        return courts;
    }
}
