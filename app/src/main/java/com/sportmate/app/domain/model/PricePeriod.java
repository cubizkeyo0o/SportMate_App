package com.sportmate.app.domain.model;

import androidx.annotation.NonNull;

import java.math.BigDecimal;

/**
 * The hourly price of a court-sport for one weekly time range, in the court's local wall-clock time
 * ({@code "HH:mm"}, on the hour or half hour). Times no period covers use the default price.
 */
public final class PricePeriod {
    private final Weekday day;
    private final String startsAt;
    private final String endsAt;
    private final BigDecimal pricePerHour;

    public PricePeriod(
            @NonNull Weekday day,
            @NonNull String startsAt,
            @NonNull String endsAt,
            @NonNull BigDecimal pricePerHour) {
        this.day = day;
        this.startsAt = startsAt;
        this.endsAt = endsAt;
        this.pricePerHour = pricePerHour;
    }

    @NonNull
    public Weekday getDay() {
        return day;
    }

    @NonNull
    public String getStartsAt() {
        return startsAt;
    }

    @NonNull
    public String getEndsAt() {
        return endsAt;
    }

    @NonNull
    public BigDecimal getPricePerHour() {
        return pricePerHour;
    }
}
