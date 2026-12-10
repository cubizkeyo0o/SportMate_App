package com.sportmate.app.data.remote.api;

import com.sportmate.app.data.remote.dto.CourtOwnerResponseDto;
import com.sportmate.app.data.remote.dto.CourtSportRequestDto;
import com.sportmate.app.data.remote.dto.ManagedCourtResponseDto;
import com.sportmate.app.data.remote.dto.ManagedCourtSportResponseDto;
import com.sportmate.app.data.remote.dto.ManagedOperatingHourResponseDto;
import com.sportmate.app.data.remote.dto.OperatingHourRequestDto;
import com.sportmate.app.data.remote.dto.PricePeriodRequestDto;
import com.sportmate.app.data.remote.dto.PricePeriodResponseDto;
import com.sportmate.app.data.remote.dto.SaveCourtRequestDto;

import java.util.List;

import retrofit2.Call;
import retrofit2.http.Body;
import retrofit2.http.DELETE;
import retrofit2.http.GET;
import retrofit2.http.POST;
import retrofit2.http.PUT;
import retrofit2.http.Path;

/**
 * Court management for Admin (every court) and CourtOwner (assigned courts). The backend checks the
 * role and ownership on every call: 403 when the caller may not manage the court, 404 when it does
 * not exist.
 */
public interface CourtManagementApi {
    /** The caller's manageable courts, any status, ordered by name. */
    @GET("api/v1/courts")
    Call<List<ManagedCourtResponseDto>> getCourts();

    @GET("api/v1/courts/{courtId}")
    Call<ManagedCourtResponseDto> getCourt(@Path("courtId") String courtId);

    /** Admin only. */
    @POST("api/v1/courts")
    Call<ManagedCourtResponseDto> createCourt(@Body SaveCourtRequestDto request);

    /** Full replacement of the editable fields; only Admin may change the owner. */
    @PUT("api/v1/courts/{courtId}")
    Call<ManagedCourtResponseDto> updateCourt(@Path("courtId") String courtId, @Body SaveCourtRequestDto request);

    /** Admin only: active users with the CourtOwner role. */
    @GET("api/v1/court-owners")
    Call<List<CourtOwnerResponseDto>> getCourtOwners();

    /** Every sport of the court, active or not. */
    @GET("api/v1/courts/{courtId}/sports")
    Call<List<ManagedCourtSportResponseDto>> getCourtSports(@Path("courtId") String courtId);

    /** 409 if the sport was already added to the court. */
    @POST("api/v1/courts/{courtId}/sports")
    Call<ManagedCourtSportResponseDto> addCourtSport(
            @Path("courtId") String courtId,
            @Body CourtSportRequestDto request);

    @PUT("api/v1/courts/{courtId}/sports/{sportId}")
    Call<ManagedCourtSportResponseDto> updateCourtSport(
            @Path("courtId") String courtId,
            @Path("sportId") String sportId,
            @Body CourtSportRequestDto request);

    /** Deactivates the court's sport; the record is kept. 204, idempotent. */
    @DELETE("api/v1/courts/{courtId}/sports/{sportId}")
    Call<Void> deactivateCourtSport(@Path("courtId") String courtId, @Path("sportId") String sportId);

    @GET("api/v1/courts/{courtId}/operating-hours")
    Call<List<ManagedOperatingHourResponseDto>> getOperatingHours(@Path("courtId") String courtId);

    /** 409 if the period overlaps another period of the same day. */
    @POST("api/v1/courts/{courtId}/operating-hours")
    Call<ManagedOperatingHourResponseDto> addOperatingHour(
            @Path("courtId") String courtId,
            @Body OperatingHourRequestDto request);

    @PUT("api/v1/courts/{courtId}/operating-hours/{id}")
    Call<ManagedOperatingHourResponseDto> updateOperatingHour(
            @Path("courtId") String courtId,
            @Path("id") String id,
            @Body OperatingHourRequestDto request);

    /** 204. */
    @DELETE("api/v1/courts/{courtId}/operating-hours/{id}")
    Call<Void> deleteOperatingHour(@Path("courtId") String courtId, @Path("id") String id);

    /** Weekly prices of one court sport, ordered by day then start time. */
    @GET("api/v1/courts/{courtId}/sports/{sportId}/price-periods")
    Call<List<PricePeriodResponseDto>> getPricePeriods(@Path("courtId") String courtId, @Path("sportId") String sportId);

    @POST("api/v1/courts/{courtId}/sports/{sportId}/price-periods")
    Call<PricePeriodResponseDto> addPricePeriod(
            @Path("courtId") String courtId,
            @Path("sportId") String sportId,
            @Body PricePeriodRequestDto request);

    @PUT("api/v1/courts/{courtId}/sports/{sportId}/price-periods/{id}")
    Call<PricePeriodResponseDto> updatePricePeriod(
            @Path("courtId") String courtId,
            @Path("sportId") String sportId,
            @Path("id") String id,
            @Body PricePeriodRequestDto request);

    @DELETE("api/v1/courts/{courtId}/sports/{sportId}/price-periods/{id}")
    Call<Void> deletePricePeriod(
            @Path("courtId") String courtId,
            @Path("sportId") String sportId,
            @Path("id") String id);
}
