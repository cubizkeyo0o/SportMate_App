package com.sportmate.app.domain.model;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.math.BigDecimal;

/** The editable information of a court, as entered when creating or editing it. */
public final class CourtDetails {
    private final String name;
    @Nullable
    private final String description;
    private final String address;
    private final String city;
    private final BigDecimal latitude;
    private final BigDecimal longitude;
    private final String timeZoneId;

    public CourtDetails(
            @NonNull String name,
            @Nullable String description,
            @NonNull String address,
            @NonNull String city,
            @NonNull BigDecimal latitude,
            @NonNull BigDecimal longitude,
            @NonNull String timeZoneId) {
        this.name = name;
        this.description = description;
        this.address = address;
        this.city = city;
        this.latitude = latitude;
        this.longitude = longitude;
        this.timeZoneId = timeZoneId;
    }

    @NonNull
    public String getName() {
        return name;
    }

    /** Null clears the description. */
    @Nullable
    public String getDescription() {
        return description;
    }

    @NonNull
    public String getAddress() {
        return address;
    }

    @NonNull
    public String getCity() {
        return city;
    }

    @NonNull
    public BigDecimal getLatitude() {
        return latitude;
    }

    @NonNull
    public BigDecimal getLongitude() {
        return longitude;
    }

    /** IANA time zone, e.g. {@code "Asia/Ho_Chi_Minh"}. */
    @NonNull
    public String getTimeZoneId() {
        return timeZoneId;
    }
}
