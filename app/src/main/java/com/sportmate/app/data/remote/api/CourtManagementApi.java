package com.sportmate.app.data.remote.api;

import com.sportmate.app.data.remote.dto.CourtOwnerResponseDto;
import com.sportmate.app.data.remote.dto.CourtUnitRequestDto;
import com.sportmate.app.data.remote.dto.ManagedCourtResponseDto;
import com.sportmate.app.data.remote.dto.ManagedCourtUnitResponseDto;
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

    /** Every court unit of the venue, active or not, ordered by name. */
    @GET("api/v1/courts/{courtId}/units")
    Call<List<ManagedCourtUnitResponseDto>> getCourtUnits(@Path("courtId") String courtId);

    /** 409 if the venue already has a court unit with this name. */
    @POST("api/v1/courts/{courtId}/units")
    Call<ManagedCourtUnitResponseDto> addCourtUnit(
            @Path("courtId") String courtId,
            @Body CourtUnitRequestDto request);

    /** 409 if another court unit of the venue has this name. */
    @PUT("api/v1/courts/{courtId}/units/{courtUnitId}")
    Call<ManagedCourtUnitResponseDto> updateCourtUnit(
            @Path("courtId") String courtId,
            @Path("courtUnitId") String courtUnitId,
            @Body CourtUnitRequestDto request);

    /** Deactivates the court unit; the record is kept. 204, idempotent. */
    @DELETE("api/v1/courts/{courtId}/units/{courtUnitId}")
    Call<Void> deactivateCourtUnit(@Path("courtId") String courtId, @Path("courtUnitId") String courtUnitId);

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

    /** Weekly prices of one court unit, ordered by day then start time. */
    @GET("api/v1/courts/{courtId}/units/{courtUnitId}/price-periods")
    Call<List<PricePeriodResponseDto>> getPricePeriods(@Path("courtId") String courtId, @Path("courtUnitId") String courtUnitId);

    @POST("api/v1/courts/{courtId}/units/{courtUnitId}/price-periods")
    Call<PricePeriodResponseDto> addPricePeriod(
            @Path("courtId") String courtId,
            @Path("courtUnitId") String courtUnitId,
            @Body PricePeriodRequestDto request);

    @PUT("api/v1/courts/{courtId}/units/{courtUnitId}/price-periods/{id}")
    Call<PricePeriodResponseDto> updatePricePeriod(
            @Path("courtId") String courtId,
            @Path("courtUnitId") String courtUnitId,
            @Path("id") String id,
            @Body PricePeriodRequestDto request);

    @DELETE("api/v1/courts/{courtId}/units/{courtUnitId}/price-periods/{id}")
    Call<Void> deletePricePeriod(
            @Path("courtId") String courtId,
            @Path("courtUnitId") String courtUnitId,
            @Path("id") String id);
}
