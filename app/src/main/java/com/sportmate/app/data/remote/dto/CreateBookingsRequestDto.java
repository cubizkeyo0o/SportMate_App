package com.sportmate.app.data.remote.dto;

import com.google.gson.annotations.SerializedName;

import java.util.List;

/** Backend {@code CreateBookingsRequest}: several bookings of one venue, created together or not at all. */
public final class CreateBookingsRequestDto {
    @SerializedName("items")
    public final List<CreateBookingRequestDto> items;

    public CreateBookingsRequestDto(List<CreateBookingRequestDto> items) {
        this.items = items;
    }
}
