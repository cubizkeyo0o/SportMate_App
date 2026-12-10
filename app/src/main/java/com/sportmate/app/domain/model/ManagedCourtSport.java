package com.sportmate.app.domain.model;

import androidx.annotation.NonNull;

import java.math.BigDecimal;

/**
 * A sport configured on a court, as its manager sees it: offered or not, with its price.
 * Identified by the sport's id within the court.
 */
public final class ManagedCourtSport {
    private final Sport sport;
    private final boolean sportActive;
    private final BigDecimal pricePerHour;
    private final String currency;
    private final boolean active;

    public ManagedCourtSport(
            @NonNull Sport sport,
            boolean sportActive,
            @NonNull BigDecimal pricePerHour,
            @NonNull String currency,
            boolean active) {
        this.sport = sport;
        this.sportActive = sportActive;
        this.pricePerHour = pricePerHour;
        this.currency = currency;
        this.active = active;
    }

    @NonNull
    public Sport getSport() {
        return sport;
    }

    /** Whether the sport itself is active system-wide; an inactive sport cannot be offered again. */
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

    /** Whether the court currently offers this sport. */
    public boolean isActive() {
        return active;
    }
}
