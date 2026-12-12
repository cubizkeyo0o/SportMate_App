package com.sportmate.app.data.remote.api;

import com.sportmate.app.data.remote.dto.AddVideoRequestDto;
import com.sportmate.app.data.remote.dto.MediaResponseDto;

import java.util.List;

import okhttp3.MultipartBody;
import okhttp3.RequestBody;
import retrofit2.Call;
import retrofit2.http.Body;
import retrofit2.http.DELETE;
import retrofit2.http.GET;
import retrofit2.http.Multipart;
import retrofit2.http.POST;
import retrofit2.http.Part;
import retrofit2.http.Path;

/**
 * Photos and videos of a venue and its court units, for Admin and the venue's CourtOwner: 403 when the
 * caller may not manage the venue, 404 when it (or the court unit) does not exist, 409 over the limits.
 * Everyone sees the media through court discovery.
 */
public interface CourtMediaApi {
    /** The venue's media first, then each court unit's, each in display order. */
    @GET("api/v1/courts/{courtId}/media")
    Call<List<MediaResponseDto>> getMedia(@Path("courtId") String courtId);

    /** JPEG, PNG or WebP, at most 5 MB. A null court unit or caption part is left out. */
    @Multipart
    @POST("api/v1/courts/{courtId}/media")
    Call<MediaResponseDto> uploadPhoto(
            @Path("courtId") String courtId,
            @Part MultipartBody.Part file,
            @Part("court_unit_id") RequestBody courtUnitId,
            @Part("caption") RequestBody caption);

    @POST("api/v1/courts/{courtId}/media/videos")
    Call<MediaResponseDto> addVideo(@Path("courtId") String courtId, @Body AddVideoRequestDto request);

    /** The venue's first photo is its cover. */
    @POST("api/v1/courts/{courtId}/media/{mediaId}/move-first")
    Call<MediaResponseDto> moveFirst(@Path("courtId") String courtId, @Path("mediaId") String mediaId);

    /** 204; an uploaded photo's file is deleted too. */
    @DELETE("api/v1/courts/{courtId}/media/{mediaId}")
    Call<Void> delete(@Path("courtId") String courtId, @Path("mediaId") String mediaId);
}
