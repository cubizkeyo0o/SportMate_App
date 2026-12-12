package com.sportmate.app.domain.model;

import androidx.annotation.NonNull;

import java.math.BigDecimal;
import java.util.Collections;
import java.util.List;

/**
 * A bookable court unit of a venue (e.g. "Court 1"), set up for one sport, with its default price for
 * one hour and the weekly price periods that override it.
 */
public final class CourtUnit {
    private final String id;
    private final String name;
    private final Sport sport;
    private final BigDecimal pricePerHour;
    private final String currency;
    private final List<PricePeriod> pricePeriods;
    private final List<CourtMedia> media;

    public CourtUnit(
            @NonNull String id,
            @NonNull String name,
            @NonNull Sport sport,
            @NonNull BigDecimal pricePerHour,
            @NonNull String currency) {
        this(id, name, sport, pricePerHour, currency, Collections.emptyList());
    }

    public CourtUnit(
            @NonNull String id,
            @NonNull String name,
            @NonNull Sport sport,
            @NonNull BigDecimal pricePerHour,
            @NonNull String currency,
            @NonNull List<PricePeriod> pricePeriods) {
        this(id, name, sport, pricePerHour, currency, pricePeriods, Collections.emptyList());
    }

    public CourtUnit(
            @NonNull String id,
            @NonNull String name,
            @NonNull Sport sport,
            @NonNull BigDecimal pricePerHour,
            @NonNull String currency,
            @NonNull List<PricePeriod> pricePeriods,
            @NonNull List<CourtMedia> media) {
        this.id = id;
        this.name = name;
        this.sport = sport;
        this.pricePerHour = pricePerHour;
        this.currency = currency;
        this.pricePeriods = pricePeriods;
        this.media = media;
    }

    /** The court unit id, which identifies what is booked. */
    @NonNull
    public String getId() {
        return id;
    }

    /** Named by the venue, e.g. {@code "Court 1"}. */
    @NonNull
    public String getName() {
        return name;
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

    /** Photos and videos of this court, in display order. */
    @NonNull
    public List<CourtMedia> getMedia() {
        return media;
    }
}
