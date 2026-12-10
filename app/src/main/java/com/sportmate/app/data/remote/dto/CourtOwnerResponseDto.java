package com.sportmate.app.data.remote.dto;

import com.google.gson.annotations.SerializedName;

/** Backend {@code CourtOwnerResponse}: a user an Admin can assign as a court owner. */
public final class CourtOwnerResponseDto {
    @SerializedName("id")
    public String id;
    @SerializedName("display_name")
    public String displayName;
    @SerializedName("email")
    public String email;
}
