package com.sportmate.app.data.repository;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import androidx.annotation.NonNull;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.sportmate.app.data.remote.api.CourtMediaApi;
import com.sportmate.app.domain.common.AppError;
import com.sportmate.app.domain.model.CourtMedia;
import com.sportmate.app.domain.model.MediaKind;
import com.sportmate.app.domain.model.PhotoSource;
import com.sportmate.app.testutil.BlockingCallback;
import com.sportmate.app.testutil.FakeTokenStorage;
import com.sportmate.app.testutil.TestNetwork;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;

import okhttp3.mockwebserver.MockResponse;
import okhttp3.mockwebserver.MockWebServer;
import okhttp3.mockwebserver.RecordedRequest;

/** Media management endpoints against the backend's JSON shapes, multipart form and status codes. */
public class CourtMediaRepositoryImplTest {
    private static final String COURT_ID = "7d4e2a10-5b3c-4f1e-9a8b-0c1d2e3f4a5b";
    private static final String UNIT_ID = "8a9b0c1d-2e3f-4a5b-8c6d-7e8f9a0b1c2d";
    private static final String MEDIA_ID = "c3d4e5f6-a7b8-4c9d-8e0f-1a2b3c4d5e6f";
    private static final byte[] PHOTO = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, 0x01, 0x02};

    private MockWebServer server;
    private CourtMediaRepositoryImpl repository;

    @Before
    public void setUp() throws Exception {
        server = new MockWebServer();
        server.start();
        CourtMediaApi api = TestNetwork.retrofit(server, new FakeTokenStorage("access-1", "refresh-1"))
                .create(CourtMediaApi.class);
        repository = new CourtMediaRepositoryImpl(api, TestNetwork.executor());
    }

    @After
    public void tearDown() throws Exception {
        server.shutdown();
    }

    @Test
    public void listMapsVenueAndCourtMedia() throws Exception {
        server.enqueue(json(200, "[" + photo(null) + "," + video(UNIT_ID) + "]"));

        BlockingCallback<List<CourtMedia>> callback = new BlockingCallback<>();
        repository.getMedia(COURT_ID, callback);
        List<CourtMedia> media = callback.await().result();

        RecordedRequest request = server.takeRequest();
        assertEquals("GET", request.getMethod());
        assertEquals("/api/v1/courts/" + COURT_ID + "/media", request.getPath());
        assertEquals("Bearer access-1", request.getHeader("Authorization"));
        assertEquals(2, media.size());
        assertNull(media.get(0).getCourtUnitId());
        assertEquals(MediaKind.IMAGE, media.get(0).getKind());
        assertEquals("/api/v1/media/0123456789abcdef0123456789abcdef.jpg", media.get(0).getUrl());
        assertEquals(UNIT_ID, media.get(1).getCourtUnitId());
        assertEquals(MediaKind.VIDEO, media.get(1).getKind());
    }

    @Test
    public void uploadSendsThePhotoCourtAndCaptionAsMultipartForm() throws Exception {
        server.enqueue(json(201, photo(UNIT_ID)));

        BlockingCallback<CourtMedia> callback = new BlockingCallback<>();
        repository.uploadPhoto(COURT_ID, UNIT_ID, "Court 1 at night", new BytesPhoto(PHOTO), callback);
        CourtMedia media = callback.await().result();

        RecordedRequest request = server.takeRequest();
        assertEquals("POST", request.getMethod());
        assertEquals("/api/v1/courts/" + COURT_ID + "/media", request.getPath());
        assertTrue(request.getHeader("Content-Type").startsWith("multipart/form-data"));
        String body = request.getBody().readString(StandardCharsets.ISO_8859_1);
        assertTrue(body.contains("name=\"file\"; filename=\"photo\""));
        assertTrue(body.contains("Content-Type: image/jpeg"));
        assertTrue(body.contains(new String(PHOTO, StandardCharsets.ISO_8859_1)));
        assertTrue(body.contains("name=\"court_unit_id\""));
        assertTrue(body.contains(UNIT_ID));
        assertTrue(body.contains("name=\"caption\""));
        assertTrue(body.contains("Court 1 at night"));
        assertEquals(UNIT_ID, media.getCourtUnitId());
    }

    @Test
    public void uploadOfAVenuePhotoWithoutCaptionLeavesThosePartsOut() throws Exception {
        server.enqueue(json(201, photo(null)));

        BlockingCallback<CourtMedia> callback = new BlockingCallback<>();
        repository.uploadPhoto(COURT_ID, null, null, new BytesPhoto(PHOTO), callback);
        callback.await().result();

        String body = server.takeRequest().getBody().readString(StandardCharsets.ISO_8859_1);
        assertTrue(body.contains("name=\"file\""));
        assertFalse(body.contains("court_unit_id"));
        assertFalse(body.contains("caption"));
    }

    @Test
    public void rejectedPhotoReportsTheBackendReason() throws Exception {
        server.enqueue(problem(400, "{\"title\":\"One or more validation errors occurred.\",\"status\":400,"
                + "\"errors\":{\"file\":[\"Only JPEG, PNG and WebP photos can be uploaded.\"]}}"));

        BlockingCallback<CourtMedia> callback = new BlockingCallback<>();
        repository.uploadPhoto(COURT_ID, null, null, new BytesPhoto(PHOTO), callback);
        AppError error = callback.await().error();

        assertEquals(AppError.Kind.VALIDATION, error.getKind());
        assertEquals("Only JPEG, PNG and WebP photos can be uploaded.", error.getFieldErrors().get("file").get(0));
    }

    @Test
    public void addVideoSendsLinkCourtAndCaption() throws Exception {
        server.enqueue(json(201, video(UNIT_ID)));

        BlockingCallback<CourtMedia> callback = new BlockingCallback<>();
        repository.addVideo(COURT_ID, UNIT_ID, "https://youtu.be/abcdefghijk", "Tour", callback);
        CourtMedia media = callback.await().result();

        RecordedRequest request = server.takeRequest();
        assertEquals("POST", request.getMethod());
        assertEquals("/api/v1/courts/" + COURT_ID + "/media/videos", request.getPath());
        JsonObject body = JsonParser.parseString(request.getBody().readUtf8()).getAsJsonObject();
        assertEquals("https://youtu.be/abcdefghijk", body.get("url").getAsString());
        assertEquals(UNIT_ID, body.get("court_unit_id").getAsString());
        assertEquals("Tour", body.get("caption").getAsString());
        assertEquals("https://img.youtube.com/vi/abcdefghijk/hqdefault.jpg", media.getPreviewUrl());
    }

    @Test
    public void overTheLimitIsAConflict() throws Exception {
        server.enqueue(problem(409, "{\"title\":\"A venue can have at most 20 photos and videos.\",\"status\":409}"));

        BlockingCallback<CourtMedia> callback = new BlockingCallback<>();
        repository.addVideo(COURT_ID, null, "https://youtu.be/abcdefghijk", null, callback);

        assertEquals(AppError.Kind.CONFLICT, callback.await().error().getKind());
    }

    @Test
    public void moveFirstAndDeleteUseTheMediaId() throws Exception {
        server.enqueue(json(200, photo(null)));
        server.enqueue(new MockResponse().setResponseCode(204));

        BlockingCallback<CourtMedia> moved = new BlockingCallback<>();
        repository.moveFirst(COURT_ID, MEDIA_ID, moved);
        moved.await().result();
        BlockingCallback<Void> deleted = new BlockingCallback<>();
        repository.delete(COURT_ID, MEDIA_ID, deleted);
        deleted.await().result();

        RecordedRequest move = server.takeRequest();
        assertEquals("POST", move.getMethod());
        assertEquals("/api/v1/courts/" + COURT_ID + "/media/" + MEDIA_ID + "/move-first", move.getPath());
        RecordedRequest delete = server.takeRequest();
        assertEquals("DELETE", delete.getMethod());
        assertEquals("/api/v1/courts/" + COURT_ID + "/media/" + MEDIA_ID, delete.getPath());
    }

    @Test
    public void callerWhoMayNotManageTheVenueIsForbidden() throws Exception {
        server.enqueue(problem(403, "{\"title\":\"Forbidden\",\"status\":403}"));

        BlockingCallback<List<CourtMedia>> callback = new BlockingCallback<>();
        repository.getMedia(COURT_ID, callback);

        assertEquals(AppError.Kind.FORBIDDEN, callback.await().error().getKind());
    }

    private static String photo(String unitId) {
        return "{\"id\":\"" + MEDIA_ID + "\",\"court_unit_id\":" + (unitId == null ? "null" : "\"" + unitId + "\"")
                + ",\"kind\":\"image\",\"url\":\"/api/v1/media/0123456789abcdef0123456789abcdef.jpg\","
                + "\"thumbnail_url\":null,\"caption\":null,\"credit\":null,\"sort_order\":1}";
    }

    private static String video(String unitId) {
        return "{\"id\":\"v-1\",\"court_unit_id\":" + (unitId == null ? "null" : "\"" + unitId + "\"")
                + ",\"kind\":\"video\",\"url\":\"https://www.youtube.com/watch?v=abcdefghijk\","
                + "\"thumbnail_url\":\"https://img.youtube.com/vi/abcdefghijk/hqdefault.jpg\","
                + "\"caption\":\"Tour\",\"credit\":null,\"sort_order\":2}";
    }

    private static MockResponse json(int code, String body) {
        return new MockResponse().setResponseCode(code).addHeader("Content-Type", "application/json").setBody(body);
    }

    private static MockResponse problem(int code, String body) {
        return new MockResponse()
                .setResponseCode(code)
                .addHeader("Content-Type", "application/problem+json")
                .setBody(body);
    }

    private static final class BytesPhoto implements PhotoSource {
        private final byte[] bytes;

        BytesPhoto(byte[] bytes) {
            this.bytes = bytes;
        }

        @NonNull
        @Override
        public String getContentType() {
            return "image/jpeg";
        }

        @Override
        public void writeTo(@NonNull OutputStream out) throws IOException {
            out.write(bytes);
        }
    }
}
