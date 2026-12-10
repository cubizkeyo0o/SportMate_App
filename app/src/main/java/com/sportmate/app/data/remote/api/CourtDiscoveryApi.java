package com.sportmate.app.data.remote.api;

import com.sportmate.app.data.remote.dto.CourtAvailabilityResponseDto;
import com.sportmate.app.data.remote.dto.DiscoveredCourtResponseDto;
import com.sportmate.app.data.remote.dto.DiscoveredCourtUnitResponseDto;
import com.sportmate.app.data.remote.dto.DiscoveredOperatingHourResponseDto;

import java.util.List;

import retrofit2.Call;
import retrofit2.http.GET;
import retrofit2.http.Path;
import retrofit2.http.Query;

/**
 * Read-only court browsing for any signed-in user. Only active courts are visible; an inactive or
 * unknown court is 404 on every detail route.
 */
public interface CourtDiscoveryApi {
    /** Active venues, ordered by name; with a sport id only those with a court unit of that sport. */
    @GET("api/v1/discovery/courts")
    Call<List<DiscoveredCourtResponseDto>> getCourts(@Query("sport_id") String sportId);

    /** The 30-minute slot grid of one venue for one sport on a venue-local date ({@code "yyyy-MM-dd"}). */
    @GET("api/v1/discovery/courts/{courtId}/availability")
    Call<CourtAvailabilityResponseDto> getAvailability(
            @Path("courtId") String courtId, @Query("sport_id") String sportId, @Query("date") String date);

    @GET("api/v1/discovery/courts/{courtId}")
    Call<DiscoveredCourtResponseDto> getCourt(@Path("courtId") String courtId);

    /** Bookable court units, ordered by name. */
    @GET("api/v1/discovery/courts/{courtId}/units")
    Call<List<DiscoveredCourtUnitResponseDto>> getCourtUnits(@Path("courtId") String courtId);

    /** Weekly periods, ordered by day then opening time. */
    @GET("api/v1/discovery/courts/{courtId}/operating-hours")
    Call<List<DiscoveredOperatingHourResponseDto>> getOperatingHours(@Path("courtId") String courtId);
}
