package com.sportmate.app.data.remote.dto;

import com.google.gson.annotations.SerializedName;

import java.math.BigDecimal;
import java.util.List;

/** Backend {@code DiscoveredCourtResponse}: a venue as any signed-in user sees it; no management fields. */
public final class DiscoveredCourtResponseDto {
    @SerializedName("id")
    public String id;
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
    /** IANA time zone, e.g. {@code "Asia/Ho_Chi_Minh"}. */
    @SerializedName("time_zone_id")
    public String timeZoneId;
    /** Snake_case CourtStatus name; discovery only returns {@code "active"}. */
    @SerializedName("status")
    public String status;
    /** Sports of the venue's bookable court units, by name. */
    @SerializedName("sports")
    public List<SportResponseDto> sports;
    /** Photos and videos of the venue itself (not of its court units), in display order. */
    @SerializedName("media")
    public List<MediaResponseDto> media;
}
