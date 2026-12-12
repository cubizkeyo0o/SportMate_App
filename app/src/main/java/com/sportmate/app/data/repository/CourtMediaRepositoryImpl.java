package com.sportmate.app.data.repository;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.sportmate.app.data.remote.ApiCallExecutor;
import com.sportmate.app.data.remote.api.CourtMediaApi;
import com.sportmate.app.data.remote.dto.AddVideoRequestDto;
import com.sportmate.app.data.remote.mapper.DtoMapper;
import com.sportmate.app.domain.common.Cancellable;
import com.sportmate.app.domain.common.ResultCallback;
import com.sportmate.app.domain.model.CourtMedia;
import com.sportmate.app.domain.model.PhotoSource;
import com.sportmate.app.domain.repository.CourtMediaRepository;

import java.io.IOException;
import java.util.List;

import javax.inject.Inject;
import javax.inject.Singleton;

import okhttp3.MediaType;
import okhttp3.MultipartBody;
import okhttp3.RequestBody;
import okio.BufferedSink;

@Singleton
public final class CourtMediaRepositoryImpl implements CourtMediaRepository {
    private static final MediaType TEXT = MediaType.get("text/plain; charset=utf-8");

    private final CourtMediaApi api;
    private final ApiCallExecutor executor;

    @Inject
    public CourtMediaRepositoryImpl(CourtMediaApi api, ApiCallExecutor executor) {
        this.api = api;
        this.executor = executor;
    }

    @Override
    public Cancellable getMedia(String courtId, ResultCallback<List<CourtMedia>> callback) {
        return executor.execute(api.getMedia(courtId), DtoMapper::toMediaList, callback);
    }

    @Override
    public Cancellable uploadPhoto(
            String courtId,
            @Nullable String courtUnitId,
            @Nullable String caption,
            PhotoSource photo,
            ResultCallback<CourtMedia> callback) {
        // The backend detects the format from the bytes; the file name only carries an extension.
        MultipartBody.Part file = MultipartBody.Part.createFormData("file", "photo", new PhotoBody(photo));
        return executor.execute(
                api.uploadPhoto(courtId, file, text(courtUnitId), text(caption)), DtoMapper::toMedia, callback);
    }

    @Override
    public Cancellable addVideo(
            String courtId,
            @Nullable String courtUnitId,
            String url,
            @Nullable String caption,
            ResultCallback<CourtMedia> callback) {
        return executor.execute(
                api.addVideo(courtId, new AddVideoRequestDto(url, courtUnitId, caption)), DtoMapper::toMedia, callback);
    }

    @Override
    public Cancellable moveFirst(String courtId, String mediaId, ResultCallback<CourtMedia> callback) {
        return executor.execute(api.moveFirst(courtId, mediaId), DtoMapper::toMedia, callback);
    }

    @Override
    public Cancellable delete(String courtId, String mediaId, ResultCallback<Void> callback) {
        return executor.executeNoContent(api.delete(courtId, mediaId), callback);
    }

    @Nullable
    private static RequestBody text(@Nullable String value) {
        return value == null ? null : RequestBody.create(value, TEXT);
    }

    /** Streams the photo while the request is sent, so it is never held in memory whole. */
    private static final class PhotoBody extends RequestBody {
        private final PhotoSource photo;

        PhotoBody(PhotoSource photo) {
            this.photo = photo;
        }

        @Nullable
        @Override
        public MediaType contentType() {
            return MediaType.parse(photo.getContentType());
        }

        @Override
        public void writeTo(@NonNull BufferedSink sink) throws IOException {
            photo.writeTo(sink.outputStream());
        }
    }
}
