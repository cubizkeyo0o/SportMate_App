package com.sportmate.app.data.remote.dto;

import com.google.gson.annotations.SerializedName;

import java.math.BigDecimal;

/** Backend {@code CourtResponse}: a court as Admin or its CourtOwner sees it, any status. */
public final class ManagedCourtResponseDto {
    @SerializedName("id")
    public String id;
    @SerializedName("owner_id")
    public String ownerId;
    @SerializedName("name")
    public String name;
    @SerializedName("description")
    public String description;
    @SerializedName("address")
    public String address;
    @SerializedName("city")
    public String city;
    @SerializedName("latitude")
    public BigDecimal latitude;
    @SerializedName("longitude")
    public BigDecimal longitude;
    @SerializedName("time_zone_id")
    public String timeZoneId;
    /** Snake_case CourtStatus name: {@code "active"} or {@code "inactive"}. */
    @SerializedName("status")
    public String status;
    @SerializedName("created_at_utc")
    public String createdAtUtc;
    @SerializedName("updated_at_utc")
    public String updatedAtUtc;
}
