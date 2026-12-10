package com.sportmate.app.data.remote.dto;

import com.google.gson.annotations.SerializedName;

import java.math.BigDecimal;

/**
 * Backend {@code CreateCourtRequest} and {@code UpdateCourtRequest}. Null fields are not sent:
 * creating sends {@code owner_id} and no status; updating sends a status and sends {@code owner_id}
 * only to change the owner (Admin). A missing description clears it.
 */
public final class SaveCourtRequestDto {
    @SerializedName("owner_id")
    public final String ownerId;
    @SerializedName("name")
    public final String name;
    @SerializedName("description")
    public final String description;
    @SerializedName("address")
    public final String address;
    @SerializedName("city")
    public final String city;
    @SerializedName("latitude")
    public final BigDecimal latitude;
    @SerializedName("longitude")
    public final BigDecimal longitude;
    @SerializedName("time_zone_id")
    public final String timeZoneId;
    @SerializedName("status")
    public final String status;

    public SaveCourtRequestDto(
            String ownerId,
            String name,
            String description,
            String address,
            String city,
            BigDecimal latitude,
            BigDecimal longitude,
            String timeZoneId,
            String status) {
        this.ownerId = ownerId;
        this.name = name;
        this.description = description;
        this.address = address;
        this.city = city;
        this.latitude = latitude;
        this.longitude = longitude;
        this.timeZoneId = timeZoneId;
        this.status = status;
    }
}
