package com.sportmate.app.data.remote.api;

import com.sportmate.app.data.remote.dto.BookingResponseDto;
import com.sportmate.app.data.remote.dto.CreateBookingRequestDto;
import com.sportmate.app.data.remote.dto.CreateBookingsRequestDto;

import java.util.List;

import retrofit2.Call;
import retrofit2.http.Body;
import retrofit2.http.GET;
import retrofit2.http.POST;
import retrofit2.http.Path;

/**
 * Bookings. A user sees their own; Admin and the court's CourtOwner also see the court's bookings.
 * Bookings the caller may not see are 404.
 */
public interface BookingApi {
    /** 201 with a Pending booking that holds the court until {@code hold_expires_at_utc}. */
    @POST("api/v1/bookings")
    Call<BookingResponseDto> create(@Body CreateBookingRequestDto request);

    /**
     * 201 with the Pending bookings, in request order. All or nothing: 400 or 409 creates none. The
     * bookings must be of one venue.
     */
    @POST("api/v1/bookings/batch")
    Call<List<BookingResponseDto>> createMany(@Body CreateBookingsRequestDto request);

    /** The caller's own bookings, ordered by start time. */
    @GET("api/v1/bookings/me")
    Call<List<BookingResponseDto>> getMine();

    @GET("api/v1/bookings/{id}")
    Call<BookingResponseDto> get(@Path("id") String id);

    /** Mock payment, no body: Pending to Confirmed while the hold runs. Booker only. */
    @POST("api/v1/bookings/{id}/pay")
    Call<BookingResponseDto> pay(@Path("id") String id);

    /** No body (the reason is optional): Pending or Confirmed to Cancelled before the start. */
    @POST("api/v1/bookings/{id}/cancel")
    Call<BookingResponseDto> cancel(@Path("id") String id);

    /** Confirmed to Completed after the booking ended. The court's CourtOwner or Admin. */
    @POST("api/v1/bookings/{id}/complete")
    Call<BookingResponseDto> complete(@Path("id") String id);

    /** Confirmed to NoShow after the booking ended. The court's CourtOwner or Admin. */
    @POST("api/v1/bookings/{id}/no-show")
    Call<BookingResponseDto> markNoShow(@Path("id") String id);

    /** Every booking of a court, ordered by start time. Admin or the court's CourtOwner. */
    @GET("api/v1/courts/{courtId}/bookings")
    Call<List<BookingResponseDto>> getCourtBookings(@Path("courtId") String courtId);
}
