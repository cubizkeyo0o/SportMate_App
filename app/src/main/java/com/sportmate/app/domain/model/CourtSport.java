package com.sportmate.app.domain.model;

import androidx.annotation.NonNull;

import java.math.BigDecimal;
import java.util.Collections;
import java.util.List;

/**
 * A sport a court offers, with its default price for one hour of the court and the weekly price
 * periods that override it.
 */
public final class CourtSport {
    private final String id;
    private final Sport sport;
    private final BigDecimal pricePerHour;
    private final String currency;
    private final List<PricePeriod> pricePeriods;

    public CourtSport(
            @NonNull String id,
            @NonNull Sport sport,
            @NonNull BigDecimal pricePerHour,
            @NonNull String currency) {
        this(id, sport, pricePerHour, currency, Collections.emptyList());
    }

    public CourtSport(
            @NonNull String id,
            @NonNull Sport sport,
            @NonNull BigDecimal pricePerHour,
            @NonNull String currency,
            @NonNull List<PricePeriod> pricePeriods) {
        this.id = id;
        this.sport = sport;
        this.pricePerHour = pricePerHour;
        this.currency = currency;
        this.pricePeriods = pricePeriods;
    }

    /** The court-sport link id, which identifies what is booked. Not the sport's id. */
    @NonNull
    public String getId() {
        return id;
    }

    @NonNull
    public Sport getSport() {
        return sport;
    }

    /** Default price for times no price period covers. Exact decimal amount; zero is valid. */
    @NonNull
    public BigDecimal getPricePerHour() {
        return pricePerHour;
    }

    /** ISO 4217 code, e.g. {@code "VND"}. */
    @NonNull
    public String getCurrency() {
        return currency;
    }

    /** Ordered by day (Sunday first) then start time. */
    @NonNull
    public List<PricePeriod> getPricePeriods() {
        return pricePeriods;
    }
}
