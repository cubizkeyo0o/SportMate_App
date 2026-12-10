package com.sportmate.app.domain.model;

import androidx.annotation.NonNull;

/** One weekly opening period of a court, with its id so it can be changed or deleted. */
public final class ManagedOperatingHour {
    private final String id;
    private final Weekday day;
    private final String opensAt;
    private final String closesAt;

    public ManagedOperatingHour(
            @NonNull String id,
            @NonNull Weekday day,
            @NonNull String opensAt,
            @NonNull String closesAt) {
        this.id = id;
        this.day = day;
        this.opensAt = opensAt;
        this.closesAt = closesAt;
    }

    @NonNull
    public String getId() {
        return id;
    }

    @NonNull
    public Weekday getDay() {
        return day;
    }

    /** Court-local {@code "HH:mm"}. */
    @NonNull
    public String getOpensAt() {
        return opensAt;
    }

    /** Court-local {@code "HH:mm"}, later than the opening time. */
    @NonNull
    public String getClosesAt() {
        return closesAt;
    }
}
