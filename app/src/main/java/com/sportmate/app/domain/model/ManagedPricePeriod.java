package com.sportmate.app.domain.model;

import androidx.annotation.NonNull;

/** A price period as a court manager sees it: with the id used to change or delete it. */
public final class ManagedPricePeriod {
    private final String id;
    private final PricePeriod period;

    public ManagedPricePeriod(@NonNull String id, @NonNull PricePeriod period) {
        this.id = id;
        this.period = period;
    }

    @NonNull
    public String getId() {
        return id;
    }

    @NonNull
    public PricePeriod getPeriod() {
        return period;
    }
}
