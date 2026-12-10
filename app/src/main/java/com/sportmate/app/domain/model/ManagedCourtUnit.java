package com.sportmate.app.domain.model;

import androidx.annotation.NonNull;

import java.math.BigDecimal;

/**
 * A court unit of a venue as its manager sees it: active or not, with its name, sport and price.
 * Identified by its id within the venue; its sport cannot change.
 */
public final class ManagedCourtUnit {
    private final String id;
    private final String name;
    private final Sport sport;
    private final boolean sportActive;
    private final BigDecimal pricePerHour;
    private final String currency;
    private final boolean active;

    public ManagedCourtUnit(
            @NonNull String id,
            @NonNull String name,
            @NonNull Sport sport,
            boolean sportActive,
            @NonNull BigDecimal pricePerHour,
            @NonNull String currency,
            boolean active) {
        this.id = id;
        this.name = name;
        this.sport = sport;
        this.sportActive = sportActive;
        this.pricePerHour = pricePerHour;
        this.currency = currency;
        this.active = active;
    }

    @NonNull
    public String getId() {
        return id;
    }

    @NonNull
    public String getName() {
        return name;
    }

    @NonNull
    public Sport getSport() {
        return sport;
    }

    /** Whether the sport itself is active system-wide; a court unit of an inactive sport cannot be reactivated. */
    public boolean isSportActive() {
        return sportActive;
    }

    @NonNull
    public BigDecimal getPricePerHour() {
        return pricePerHour;
    }

    @NonNull
    public String getCurrency() {
        return currency;
    }

    /** Whether the court unit currently takes bookings. */
    public boolean isActive() {
        return active;
    }
}
