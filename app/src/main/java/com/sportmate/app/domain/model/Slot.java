package com.sportmate.app.domain.model;

import androidx.annotation.NonNull;

import java.math.BigDecimal;

/** One 30-minute slot of a court on one day, in the court's local time ({@code "HH:mm"}). */
public final class Slot {
    private final String startTime;
    private final String endTime;
    private final long startsAtUtcMillis;
    private final long endsAtUtcMillis;
    private final SlotStatus status;
    private final BigDecimal pricePerHour;

    public Slot(
            @NonNull String startTime,
            @NonNull String endTime,
            long startsAtUtcMillis,
            long endsAtUtcMillis,
            @NonNull SlotStatus status,
            @NonNull BigDecimal pricePerHour) {
        this.startTime = startTime;
        this.endTime = endTime;
        this.startsAtUtcMillis = startsAtUtcMillis;
        this.endsAtUtcMillis = endsAtUtcMillis;
        this.status = status;
        this.pricePerHour = pricePerHour;
    }

    @NonNull
    public String getStartTime() {
        return startTime;
    }

    @NonNull
    public String getEndTime() {
        return endTime;
    }

    public long getStartsAtUtcMillis() {
        return startsAtUtcMillis;
    }

    public long getEndsAtUtcMillis() {
        return endsAtUtcMillis;
    }

    @NonNull
    public SlotStatus getStatus() {
        return status;
    }

    /** The hourly price that applies to this slot; the slot itself costs half of it. */
    @NonNull
    public BigDecimal getPricePerHour() {
        return pricePerHour;
    }

    public boolean isFree() {
        return status == SlotStatus.FREE;
    }
}
