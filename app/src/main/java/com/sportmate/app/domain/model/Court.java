package com.sportmate.app.domain.model;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.math.BigDecimal;
import java.util.Collections;
import java.util.List;

/** A discoverable venue; its bookable courts are {@link CourtUnit}s, each for one sport. */
public final class Court {
    private final String id;
    private final String name;
    @Nullable
    private final String description;
    private final String address;
    private final String city;
    private final BigDecimal latitude;
    private final BigDecimal longitude;
    private final String timeZoneId;
    private final CourtStatus status;
    private final List<Sport> sports;
    private final List<CourtMedia> media;

    public Court(
            @NonNull String id,
            @NonNull String name,
            @Nullable String description,
            @NonNull String address,
            @NonNull String city,
            @NonNull BigDecimal latitude,
            @NonNull BigDecimal longitude,
            @NonNull String timeZoneId,
            @NonNull CourtStatus status) {
        this(id, name, description, address, city, latitude, longitude, timeZoneId, status, Collections.emptyList());
    }

    public Court(
            @NonNull String id,
            @NonNull String name,
            @Nullable String description,
            @NonNull String address,
            @NonNull String city,
            @NonNull BigDecimal latitude,
            @NonNull BigDecimal longitude,
            @NonNull String timeZoneId,
            @NonNull CourtStatus status,
            @NonNull List<Sport> sports) {
        this(id, name, description, address, city, latitude, longitude, timeZoneId, status, sports,
                Collections.emptyList());
    }

    public Court(
            @NonNull String id,
            @NonNull String name,
            @Nullable String description,
            @NonNull String address,
            @NonNull String city,
            @NonNull BigDecimal latitude,
            @NonNull BigDecimal longitude,
            @NonNull String timeZoneId,
            @NonNull CourtStatus status,
            @NonNull List<Sport> sports,
            @NonNull List<CourtMedia> media) {
        this.id = id;
        this.name = name;
        this.description = description;
        this.address = address;
        this.city = city;
        this.latitude = latitude;
        this.longitude = longitude;
        this.timeZoneId = timeZoneId;
        this.status = status;
        this.sports = sports;
        this.media = media;
    }

    @NonNull
    public String getId() {
        return id;
    }

    @NonNull
    public String getName() {
        return name;
    }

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

    /** IANA time zone the court's operating hours are expressed in. */
    @NonNull
    public String getTimeZoneId() {
        return timeZoneId;
    }

    @NonNull
    public CourtStatus getStatus() {
        return status;
    }

    /** Sports of the venue's bookable court units, by name; empty when unknown. */
    @NonNull
    public List<Sport> getSports() {
        return sports;
    }

    /** Photos and videos of the venue itself, in display order; empty when there are none. */
    @NonNull
    public List<CourtMedia> getMedia() {
        return media;
    }

    /** The venue's first photo or video preview, shown on its card; null when it has none. */
    @Nullable
    public CourtMedia getCover() {
        for (CourtMedia item : media) {
            if (item.getKind() != MediaKind.UNKNOWN && item.getPreviewUrl() != null) {
                return item;
            }
        }
        return null;
    }
}
