package com.sportmate.app.data.repository;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.sportmate.app.data.remote.api.PlayRequestApi;
import com.sportmate.app.domain.common.AppError;
import com.sportmate.app.domain.model.ParticipantStatus;
import com.sportmate.app.domain.model.PlayRequest;
import com.sportmate.app.domain.model.PlayRequestPage;
import com.sportmate.app.domain.model.PlayRequestParticipant;
import com.sportmate.app.domain.model.PlayRequestStatus;
import com.sportmate.app.domain.model.SkillLevel;
import com.sportmate.app.testutil.BlockingCallback;
import com.sportmate.app.testutil.FakeTokenStorage;
import com.sportmate.app.testutil.PlayRequestJson;
import com.sportmate.app.testutil.TestNetwork;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import java.util.List;

import okhttp3.HttpUrl;
import okhttp3.mockwebserver.MockResponse;
import okhttp3.mockwebserver.MockWebServer;
import okhttp3.mockwebserver.RecordedRequest;

/** api/v1/play-requests against the backend's JSON shapes and status codes. */
public class PlayRequestRepositoryImplTest {
    private static final String BASE = "/api/v1/play-requests";

    private MockWebServer server;
    private PlayRequestRepositoryImpl repository;

    @Before
    public void setUp() throws Exception {
        server = new MockWebServer();
        server.start();
        PlayRequestApi api = TestNetwork.retrofit(server, new FakeTokenStorage("access-1", "refresh-1"))
                .create(PlayRequestApi.class);
        repository = new PlayRequestRepositoryImpl(api, TestNetwork.executor());
    }

    @After
    public void tearDown() throws Exception {
        server.shutdown();
    }

    // --- Reading ---

    @Test
    public void hostViewMapsEveryFieldIncludingCoordinatesAndParticipants() throws Exception {
        server.enqueue(json(200, PlayRequestJson.hostWithParticipant("pending")));

        BlockingCallback<PlayRequest> callback = new BlockingCallback<>();
        repository.get(PlayRequestJson.REQUEST_ID, callback);
        PlayRequest request = callback.await().result();

        RecordedRequest recorded = server.takeRequest();
        assertEquals("GET", recorded.getMethod());
        assertEquals(BASE + "/" + PlayRequestJson.REQUEST_ID, recorded.getPath());
        assertEquals("Bearer access-1", recorded.getHeader("Authorization"));

        assertEquals(PlayRequestJson.REQUEST_ID, request.getId());
        assertEquals(PlayRequestJson.SPORT_ID, request.getSportId());
        assertEquals("Badminton", request.getSportName());
        assertEquals("Evening doubles", request.getTitle());
        assertEquals("Bring a racket", request.getDescription());
        // DateTimeOffset values with an explicit +00:00 offset.
        assertEquals(PlayRequestJson.START, request.getStartsAtUtcMillis());
        assertEquals(PlayRequestJson.END, request.getEndsAtUtcMillis());
        assertEquals(2, request.getSpotsNeeded());
        assertEquals(0, request.getAcceptedCount());
        assertEquals("District 1 hall", request.getLocationName());
        assertEquals(SkillLevel.INTERMEDIATE, request.getMinSkillLevel());
        assertEquals(SkillLevel.ADVANCED, request.getMaxSkillLevel());
        assertEquals(PlayRequestStatus.OPEN, request.getStatus());
        assertEquals("Hana", request.getHostDisplayName());
        assertEquals(SkillLevel.ADVANCED, request.getHostSkillLevel());
        assertNull(request.getMyParticipantStatus());
        assertEquals(Double.valueOf(10.776889), request.getLatitude());
        assertEquals(Double.valueOf(106.700806), request.getLongitude());
        assertTrue(request.isHost());

        PlayRequestParticipant participant = request.getParticipants().get(0);
        assertEquals(PlayRequestJson.PARTICIPANT_ID, participant.getId());
        assertEquals("Minh", participant.getDisplayName());
        assertEquals(SkillLevel.INTERMEDIATE, participant.getSkillLevel());
        assertEquals(ParticipantStatus.PENDING, participant.getStatus());
    }

    @Test
    public void playerViewHasNoCoordinatesAndIsNotTheHost() throws Exception {
        server.enqueue(json(200, PlayRequestJson.playerView("full", "\"accepted\"")));

        BlockingCallback<PlayRequest> callback = new BlockingCallback<>();
        repository.get(PlayRequestJson.REQUEST_ID, callback);
        PlayRequest request = callback.await().result();

        assertNull(request.getLatitude());
        assertNull(request.getLongitude());
        assertFalse(request.isHost());
        assertEquals(PlayRequestStatus.FULL, request.getStatus());
        assertEquals(ParticipantStatus.ACCEPTED, request.getMyParticipantStatus());
        assertTrue(request.getParticipants().isEmpty());
    }

    @Test
    public void discoverSendsOnlyTheFiltersThatAreSet() throws Exception {
        server.enqueue(json(200, PlayRequestJson.page("[" + PlayRequestJson.playerView("open", "null") + "]", 1, 20, 21)));
        server.enqueue(json(200, PlayRequestJson.page("[]", 1, 20, 0)));

        BlockingCallback<PlayRequestPage> all = new BlockingCallback<>();
        repository.discover(null, null, null, null, null, null, 1, 20, all);
        PlayRequestPage page = all.await().result();
        assertEquals(BASE + "?page=1&page_size=20", server.takeRequest().getPath());
        assertEquals(1, page.getItems().size());
        assertEquals(21, page.getTotalCount());
        assertTrue(page.hasNextPage());

        BlockingCallback<PlayRequestPage> filtered = new BlockingCallback<>();
        repository.discover(PlayRequestJson.SPORT_ID, "2099-10-05T00:00:00Z", "2099-10-05T23:59:00Z",
                10.77, 106.7, 5.0, 2, 20, filtered);
        filtered.await().result();
        HttpUrl url = server.takeRequest().getRequestUrl();
        assertEquals(BASE, url.encodedPath());
        assertEquals(PlayRequestJson.SPORT_ID, url.queryParameter("sport_id"));
        assertEquals("2099-10-05T00:00:00Z", url.queryParameter("starts_from_utc"));
        assertEquals("2099-10-05T23:59:00Z", url.queryParameter("starts_to_utc"));
        assertEquals("10.77", url.queryParameter("latitude"));
        assertEquals("106.7", url.queryParameter("longitude"));
        assertEquals("5.0", url.queryParameter("radius_km"));
        assertEquals("2", url.queryParameter("page"));
    }

    @Test
    public void hostedAndJoinedListsUseTheirRoutes() throws Exception {
        server.enqueue(json(200, PlayRequestJson.page("[]", 1, 20, 0)));
        server.enqueue(json(200, PlayRequestJson.page("[]", 3, 20, 0)));

        BlockingCallback<PlayRequestPage> mine = new BlockingCallback<>();
        repository.getMine(1, 20, mine);
        mine.await().result();
        BlockingCallback<PlayRequestPage> joined = new BlockingCallback<>();
        repository.getMyParticipations(3, 20, joined);
        joined.await().result();

        assertEquals(BASE + "/me?page=1&page_size=20", server.takeRequest().getPath());
        assertEquals(BASE + "/me/participations?page=3&page_size=20", server.takeRequest().getPath());
    }

    @Test
    public void participantListIsReadForTheHost() throws Exception {
        server.enqueue(json(200, "[" + PlayRequestJson.participant("withdrawn") + "]"));

        BlockingCallback<List<PlayRequestParticipant>> callback = new BlockingCallback<>();
        repository.getParticipants(PlayRequestJson.REQUEST_ID, callback);
        List<PlayRequestParticipant> participants = callback.await().result();

        assertEquals(BASE + "/" + PlayRequestJson.REQUEST_ID + "/participants", server.takeRequest().getPath());
        assertEquals(ParticipantStatus.WITHDRAWN, participants.get(0).getStatus());
    }

    // --- Writing ---

    @Test
    public void createSendsUtcInstantsAndOmitsEmptyOptionalFields() throws Exception {
        server.enqueue(json(201, PlayRequestJson.hostOpen()));

        BlockingCallback<PlayRequest> callback = new BlockingCallback<>();
        repository.create(PlayRequestJson.SPORT_ID, "Evening doubles", null, PlayRequestJson.START, PlayRequestJson.END,
                2, 10.776889, 106.700806, "intermediate", null, "District 1 hall", callback);
        PlayRequest created = callback.await().result();

        RecordedRequest recorded = server.takeRequest();
        assertEquals("POST", recorded.getMethod());
        assertEquals(BASE, recorded.getPath());
        assertEquals("{\"sport_id\":\"" + PlayRequestJson.SPORT_ID + "\",\"title\":\"Evening doubles\","
                + "\"starts_at\":\"2099-10-05T11:00:00Z\",\"ends_at\":\"2099-10-05T13:00:00Z\","
                + "\"spots_needed\":2,\"latitude\":10.776889,\"longitude\":106.700806,"
                + "\"min_skill_level\":\"intermediate\",\"location_name\":\"District 1 hall\"}",
                recorded.getBody().readUtf8());
        assertTrue(created.isHost());
    }

    @Test
    public void updatePutsEveryEditableFieldAndMapsTheResult() throws Exception {
        server.enqueue(json(200, PlayRequestJson.hostWithParticipant("pending")));

        BlockingCallback<PlayRequest> callback = new BlockingCallback<>();
        repository.update(PlayRequestJson.REQUEST_ID, PlayRequestJson.SPORT_ID, "Evening doubles", "Indoor court 3",
                PlayRequestJson.START, PlayRequestJson.END, 2, 10.776889, 106.700806, "intermediate", "advanced",
                null, callback);
        PlayRequest updated = callback.await().result();

        RecordedRequest recorded = server.takeRequest();
        assertEquals("PUT", recorded.getMethod());
        assertEquals(BASE + "/" + PlayRequestJson.REQUEST_ID, recorded.getPath());
        assertEquals("Bearer access-1", recorded.getHeader("Authorization"));
        // A cleared location name is omitted, which the backend reads as no value.
        assertEquals("{\"sport_id\":\"" + PlayRequestJson.SPORT_ID + "\",\"title\":\"Evening doubles\","
                + "\"description\":\"Indoor court 3\","
                + "\"starts_at\":\"2099-10-05T11:00:00Z\",\"ends_at\":\"2099-10-05T13:00:00Z\","
                + "\"spots_needed\":2,\"latitude\":10.776889,\"longitude\":106.700806,"
                + "\"min_skill_level\":\"intermediate\",\"max_skill_level\":\"advanced\"}",
                recorded.getBody().readUtf8());
        assertEquals(1, updated.getParticipants().size());
    }

    @Test
    public void updateRejectedForLockedDetailsKeepsTheBackendMessage() throws Exception {
        server.enqueue(problem(409,
                "{\"title\":\"Matching details cannot be changed after a participant has requested to join.\",\"status\":409}"));

        BlockingCallback<PlayRequest> callback = new BlockingCallback<>();
        repository.update(PlayRequestJson.REQUEST_ID, PlayRequestJson.SPORT_ID, "Changed", null,
                PlayRequestJson.START, PlayRequestJson.END, 2, 10.776889, 106.700806, null, null, null, callback);
        AppError error = callback.await().error();

        assertEquals(AppError.Kind.CONFLICT, error.getKind());
        assertEquals("Matching details cannot be changed after a participant has requested to join.", error.getMessage());
    }

    @Test
    public void participantActionsPostToTheirRoutes() throws Exception {
        String id = PlayRequestJson.REQUEST_ID;
        String participant = PlayRequestJson.PARTICIPANT_ID;
        for (int i = 0; i < 6; i++) {
            server.enqueue(json(200, PlayRequestJson.hostOpen()));
        }

        await(c -> repository.join(id, c));
        await(c -> repository.withdraw(id, c));
        await(c -> repository.accept(id, participant, c));
        await(c -> repository.reject(id, participant, c));
        await(c -> repository.cancel(id, c));
        await(c -> repository.complete(id, c));

        String[] expected = {
                BASE + "/" + id + "/participants",
                BASE + "/" + id + "/withdraw",
                BASE + "/" + id + "/participants/" + participant + "/accept",
                BASE + "/" + id + "/participants/" + participant + "/reject",
                BASE + "/" + id + "/cancel",
                BASE + "/" + id + "/complete",
        };
        for (String path : expected) {
            RecordedRequest recorded = server.takeRequest();
            assertEquals("POST", recorded.getMethod());
            assertEquals(path, recorded.getPath());
        }
    }

    @Test
    public void conflictsAndHiddenRequestsKeepTheBackendMessage() throws Exception {
        // The backend's exception middleware puts the message in the ProblemDetails title.
        server.enqueue(problem(409, "{\"title\":\"This play request is not accepting join requests.\",\"status\":409}"));
        server.enqueue(problem(404, "{\"title\":\"Play request not found.\",\"status\":404}"));

        BlockingCallback<PlayRequest> join = new BlockingCallback<>();
        repository.join(PlayRequestJson.REQUEST_ID, join);
        AppError conflict = join.await().error();
        assertEquals(AppError.Kind.CONFLICT, conflict.getKind());
        assertEquals("This play request is not accepting join requests.", conflict.getMessage());

        BlockingCallback<PlayRequest> get = new BlockingCallback<>();
        repository.get(PlayRequestJson.REQUEST_ID, get);
        assertEquals(AppError.Kind.NOT_FOUND, get.await().error().getKind());
    }

    private interface Call {
        void run(BlockingCallback<PlayRequest> callback);
    }

    private static void await(Call call) throws InterruptedException {
        BlockingCallback<PlayRequest> callback = new BlockingCallback<>();
        call.run(callback);
        callback.await().result();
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
}
