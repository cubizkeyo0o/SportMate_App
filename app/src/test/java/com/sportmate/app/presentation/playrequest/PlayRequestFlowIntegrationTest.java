package com.sportmate.app.presentation.playrequest;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import androidx.annotation.Nullable;
import androidx.arch.core.executor.testing.InstantTaskExecutorRule;
import androidx.lifecycle.SavedStateHandle;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.sportmate.app.data.remote.api.PlayRequestApi;
import com.sportmate.app.data.remote.api.SportApi;
import com.sportmate.app.data.remote.api.UserApi;
import com.sportmate.app.data.repository.PlayRequestRepositoryImpl;
import com.sportmate.app.data.repository.SportRepositoryImpl;
import com.sportmate.app.data.repository.UserSportProfileRepositoryImpl;
import com.sportmate.app.domain.model.ParticipantStatus;
import com.sportmate.app.domain.model.PlayRequest;
import com.sportmate.app.domain.model.PlayRequestParticipant;
import com.sportmate.app.domain.model.PlayRequestStatus;
import com.sportmate.app.presentation.common.UiState;
import com.sportmate.app.presentation.common.UiText;
import com.sportmate.app.testutil.BlockingCallback;
import com.sportmate.app.testutil.ControllableProfileRepositories;
import com.sportmate.app.testutil.FakeTokenStorage;
import com.sportmate.app.testutil.LiveDataTestUtil;
import com.sportmate.app.testutil.PlayRequestJson;
import com.sportmate.app.testutil.TestNetwork;

import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;

import java.math.BigDecimal;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import okhttp3.mockwebserver.Dispatcher;
import okhttp3.mockwebserver.MockResponse;
import okhttp3.mockwebserver.MockWebServer;
import okhttp3.mockwebserver.RecordedRequest;
import retrofit2.Retrofit;

/**
 * Create, discover, join, accept, withdraw and edit through the real repositories, Retrofit and
 * OkHttp, against a stub that answers like the backend for one host, one player and one request.
 */
public class PlayRequestFlowIntegrationTest {
    private static final String HOST = "Bearer host-token";
    private static final String PLAYER = "Bearer player-token";

    @Rule
    public InstantTaskExecutorRule instantTaskExecutorRule = new InstantTaskExecutorRule();

    private MockWebServer server;
    private BackendStub backend;
    private PlayRequestRepositoryImpl hostRequests;
    private PlayRequestRepositoryImpl playerRequests;
    private UserSportProfileRepositoryImpl hostProfiles;
    private SportRepositoryImpl playerSports;

    @Before
    public void setUp() throws Exception {
        server = new MockWebServer();
        backend = new BackendStub();
        server.setDispatcher(backend);
        server.start();
        Retrofit host = TestNetwork.retrofit(server, new FakeTokenStorage("host-token", "refresh-1"));
        Retrofit player = TestNetwork.retrofit(server, new FakeTokenStorage("player-token", "refresh-2"));
        hostRequests = new PlayRequestRepositoryImpl(host.create(PlayRequestApi.class), TestNetwork.executor());
        playerRequests = new PlayRequestRepositoryImpl(player.create(PlayRequestApi.class), TestNetwork.executor());
        hostProfiles = new UserSportProfileRepositoryImpl(host.create(UserApi.class), TestNetwork.executor());
        playerSports = new SportRepositoryImpl(player.create(SportApi.class), TestNetwork.executor());
    }

    @After
    public void tearDown() throws Exception {
        server.shutdown();
    }

    @Test
    public void createDiscoverJoinAcceptAndWithdraw() throws Exception {
        // The host creates a request for one additional player.
        CreatePlayRequestViewModel create = new CreatePlayRequestViewModel(hostProfiles, hostRequests);
        List<?> offered = LiveDataTestUtil.await(create.getProfiles(), s -> s.getStatus() == UiState.Status.SUCCESS).getData();
        assertEquals(1, offered.size());
        create.create(ControllableProfileRepositories.sport(PlayRequestJson.SPORT_ID, "Badminton"), "Evening doubles",
                null, PlayRequestJson.START, PlayRequestJson.END, 1, 10.776889, 106.700806, "intermediate", null,
                "District 1 hall");
        PlayRequest created = LiveDataTestUtil.await(create.getCreated(), s -> s.getStatus() == UiState.Status.SUCCESS).getData();
        assertTrue(created.isHost());
        assertEquals("{\"sport_id\":\"" + PlayRequestJson.SPORT_ID + "\",\"title\":\"Evening doubles\","
                + "\"starts_at\":\"2099-10-05T11:00:00Z\",\"ends_at\":\"2099-10-05T13:00:00Z\",\"spots_needed\":1,"
                + "\"latitude\":10.776889,\"longitude\":106.700806,\"min_skill_level\":\"intermediate\","
                + "\"location_name\":\"District 1 hall\"}", backend.createBody);

        // The player finds it in discovery, without the host's coordinates.
        PlayRequestsViewModel list = new PlayRequestsViewModel(playerRequests, playerSports);
        list.refresh();
        PlayRequest found = LiveDataTestUtil.await(list.getResults(), s -> s.getStatus() == UiState.Status.SUCCESS)
                .getData().getItems().get(0);
        assertFalse(found.isHost());
        assertEquals(PlayRequestStatus.OPEN, found.getStatus());

        // The player asks to join.
        PlayRequestDetailViewModel playerDetail = new PlayRequestDetailViewModel(playerRequests);
        playerDetail.load(found.getId());
        awaitRequest(playerDetail, r -> r.getStatus() == PlayRequestStatus.OPEN);
        playerDetail.performAction(PlayRequestDetailViewModel.Action.JOIN, null);
        awaitRequest(playerDetail, r -> r.getMyParticipantStatus() == ParticipantStatus.PENDING);

        // The host sees the join request and accepts it, which fills the request.
        PlayRequestDetailViewModel hostDetail = new PlayRequestDetailViewModel(hostRequests);
        hostDetail.load(created.getId());
        List<PlayRequestParticipant> participants = LiveDataTestUtil.await(hostDetail.getParticipants(),
                s -> s.getStatus() == UiState.Status.SUCCESS && !s.getData().isEmpty()).getData();
        assertEquals(ParticipantStatus.PENDING, participants.get(0).getStatus());
        hostDetail.performAction(PlayRequestDetailViewModel.Action.ACCEPT, participants.get(0).getId());
        PlayRequest full = awaitRequest(hostDetail, r -> r.getStatus() == PlayRequestStatus.FULL);
        assertEquals(1, full.getAcceptedCount());

        // The accepted player withdraws, which reopens it.
        playerDetail.performAction(PlayRequestDetailViewModel.Action.WITHDRAW, null);
        PlayRequest reopened = awaitRequest(playerDetail,
                r -> r.getMyParticipantStatus() == ParticipantStatus.WITHDRAWN);
        assertEquals(PlayRequestStatus.OPEN, reopened.getStatus());
        assertEquals(0, reopened.getAcceptedCount());
    }

    @Test
    public void hostEditsEverythingUntilSomeoneAsksToJoin() throws Exception {
        backend.seed();

        EditPlayRequestViewModel edit = edit();
        EditPlayRequestViewModel.Options options = awaitOptions(edit);
        assertFalse(options.matchingLocked);
        EditPlayRequestViewModel.Input input = unchanged(options.request);
        input.title = "Morning singles";
        input.spots = "3";
        input.latitude = "10.8";
        input.minSkillLevel = null;
        input.description = "";
        edit.save(input);
        PlayRequest updated = LiveDataTestUtil.await(edit.getSaved(), e -> true).getContentIfNotHandled();

        assertEquals("PUT", backend.updateMethod);
        assertEquals("{\"sport_id\":\"" + PlayRequestJson.SPORT_ID + "\",\"title\":\"Morning singles\","
                + "\"starts_at\":\"2099-10-05T11:00:00Z\",\"ends_at\":\"2099-10-05T13:00:00Z\",\"spots_needed\":3,"
                + "\"latitude\":10.8,\"longitude\":106.700806,\"max_skill_level\":\"advanced\","
                + "\"location_name\":\"District 1 hall\"}", backend.updateBody);
        assertEquals("Morning singles", updated.getTitle());
        assertEquals(3, updated.getSpotsNeeded());
        assertEquals(Double.valueOf(10.8), updated.getLatitude());
        assertEquals(null, updated.getMinSkillLevel());
        assertEquals(null, updated.getDescription());
    }

    @Test
    public void afterAJoinRequestOnlyDescriptionAndLocationNameChange() throws Exception {
        backend.seed();
        join();

        EditPlayRequestViewModel edit = edit();
        EditPlayRequestViewModel.Options options = awaitOptions(edit);
        assertTrue(options.matchingLocked);
        EditPlayRequestViewModel.Input input = unchanged(options.request);
        input.description = "Indoor court 3";
        input.locationName = "Phu Tho stadium";
        edit.save(input);
        LiveDataTestUtil.await(edit.getSaved(), e -> true);

        // The stub rejects any change to the matching details, so this also proves they were sent unchanged.
        assertEquals(1, backend.updates.get());
        assertEquals("Indoor court 3", backend.description);
        assertEquals("Phu Tho stadium", backend.locationName);
        assertEquals("Evening doubles", backend.title);
        assertEquals(new BigDecimal("10.776889"), backend.latitude);
    }

    @Test
    public void aJoinWhileEditingIsReportedAndLocksTheForm() throws Exception {
        backend.seed();
        EditPlayRequestViewModel edit = edit();
        EditPlayRequestViewModel.Input input = unchanged(awaitOptions(edit).request);

        join();
        input.title = "Morning singles";
        edit.save(input);

        UiText reason = LiveDataTestUtil.await(edit.getError(), e -> true);
        assertEquals(UiText.raw("Matching details cannot be changed after a participant has requested to join."), reason);
        EditPlayRequestViewModel.Options reloaded = LiveDataTestUtil.await(edit.getOptions(),
                s -> s.getStatus() == UiState.Status.SUCCESS && s.getData().matchingLocked).getData();
        assertEquals("Evening doubles", reloaded.request.getTitle());
        assertEquals("Evening doubles", backend.title);
    }

    private EditPlayRequestViewModel edit() {
        return new EditPlayRequestViewModel(hostRequests, hostProfiles, new SavedStateHandle(
                Collections.singletonMap(EditPlayRequestViewModel.ARG_REQUEST_ID, PlayRequestJson.REQUEST_ID)));
    }

    private void join() throws InterruptedException {
        BlockingCallback<PlayRequest> callback = new BlockingCallback<>();
        playerRequests.join(PlayRequestJson.REQUEST_ID, callback);
        assertEquals(ParticipantStatus.PENDING, callback.await().result().getMyParticipantStatus());
    }

    private static EditPlayRequestViewModel.Options awaitOptions(EditPlayRequestViewModel edit) throws InterruptedException {
        return LiveDataTestUtil.await(edit.getOptions(), s -> s.getStatus() == UiState.Status.SUCCESS).getData();
    }

    private static PlayRequest awaitRequest(
            PlayRequestDetailViewModel detail,
            LiveDataTestUtil.Condition<PlayRequest> condition) throws InterruptedException {
        return LiveDataTestUtil.await(detail.getRequest(),
                s -> s.getStatus() == UiState.Status.SUCCESS && condition.test(s.getData())).getData();
    }

    /** The form as the edit screen fills it from the request. */
    private static EditPlayRequestViewModel.Input unchanged(PlayRequest request) {
        EditPlayRequestViewModel.Input input = new EditPlayRequestViewModel.Input();
        input.sportId = request.getSportId();
        input.title = request.getTitle();
        input.description = request.getDescription();
        input.startsAtUtcMillis = request.getStartsAtUtcMillis();
        input.endsAtUtcMillis = request.getEndsAtUtcMillis();
        input.spots = String.valueOf(request.getSpotsNeeded());
        input.latitude = EditPlayRequestViewModel.coordinateText(request.getLatitude());
        input.longitude = EditPlayRequestViewModel.coordinateText(request.getLongitude());
        input.minSkillLevel = request.getMinSkillLevel();
        input.maxSkillLevel = request.getMaxSkillLevel();
        input.locationName = request.getLocationName();
        return input;
    }

    /**
     * Answers like the backend for a host (with a Badminton profile), one other player and one
     * request: host-only coordinates and participants, capacity and the edit lock (rules 12.2, 12.3).
     */
    private static final class BackendStub extends Dispatcher {
        private static final String BASE = "/api/v1/play-requests";
        private static final String REQUEST = BASE + "/" + PlayRequestJson.REQUEST_ID;

        final AtomicInteger updates = new AtomicInteger();
        volatile String createBody;
        volatile String updateBody;
        volatile String updateMethod;

        boolean exists;
        String sportId;
        String title;
        String description;
        String startsAt;
        String endsAt;
        int spots;
        BigDecimal latitude;
        BigDecimal longitude;
        String minSkill;
        String maxSkill;
        String locationName;
        String status;
        /** The single other player's participant record, or null. */
        String participantStatus;

        synchronized void seed() {
            store(JsonParser.parseString("{\"sport_id\":\"" + PlayRequestJson.SPORT_ID + "\","
                    + "\"title\":\"Evening doubles\",\"description\":\"Bring a racket\","
                    + "\"starts_at\":\"2099-10-05T11:00:00Z\",\"ends_at\":\"2099-10-05T13:00:00Z\",\"spots_needed\":2,"
                    + "\"latitude\":10.776889,\"longitude\":106.700806,\"min_skill_level\":\"intermediate\","
                    + "\"max_skill_level\":\"advanced\",\"location_name\":\"District 1 hall\"}").getAsJsonObject());
            exists = true;
            status = "open";
        }

        @Override
        public synchronized MockResponse dispatch(RecordedRequest request) {
            String auth = request.getHeader("Authorization");
            boolean host = HOST.equals(auth);
            if (!host && !PLAYER.equals(auth)) {
                return new MockResponse().setResponseCode(401);
            }
            String method = request.getMethod();
            String path = request.getRequestUrl().encodedPath();
            String body = request.getBody().readUtf8();

            if (method.equals("GET") && path.equals("/api/v1/users/me/sports")) {
                return json(200, "[{\"sport\":{\"id\":\"" + PlayRequestJson.SPORT_ID + "\",\"name\":\"Badminton\","
                        + "\"slug\":\"badminton\",\"is_active\":true},\"skill_level\":\"advanced\"}]");
            }
            if (method.equals("GET") && path.equals("/api/v1/sports")) {
                return json(200, "[{\"id\":\"" + PlayRequestJson.SPORT_ID + "\",\"name\":\"Badminton\",\"slug\":\"badminton\"}]");
            }
            if (method.equals("POST") && path.equals(BASE) && host) {
                createBody = body;
                store(JsonParser.parseString(body).getAsJsonObject());
                exists = true;
                status = "open";
                return json(201, view(true));
            }
            if (method.equals("GET") && path.equals(BASE)) {
                boolean listed = exists && !host && (status.equals("open") || status.equals("full"));
                return json(200, PlayRequestJson.page(listed ? "[" + view(false) + "]" : "[]", 1, 20, listed ? 1 : 0));
            }
            if (!exists || !path.startsWith(REQUEST)) {
                return problem(404, "Play request not found.");
            }
            String action = path.substring(REQUEST.length());
            boolean active = status.equals("open") || status.equals("full");

            if (method.equals("GET") && action.isEmpty()) {
                return json(200, view(host));
            }
            if (method.equals("PUT") && action.isEmpty() && host) {
                if (!active) {
                    return problem(409, "Only open or full play requests can be edited.");
                }
                JsonObject update = JsonParser.parseString(body).getAsJsonObject();
                if (participantStatus != null && matchingChanged(update)) {
                    return problem(409, "Matching details cannot be changed after a participant has requested to join.");
                }
                updateMethod = method;
                updateBody = body;
                updates.incrementAndGet();
                store(update);
                return json(200, view(true));
            }
            if (method.equals("GET") && action.equals("/participants") && host) {
                return json(200, participantsJson());
            }
            if (method.equals("POST") && action.equals("/participants") && !host) {
                if (!status.equals("open")) {
                    return problem(409, "This play request is not accepting join requests.");
                }
                participantStatus = "pending";
                return json(200, view(false));
            }
            if (method.equals("POST") && action.equals("/participants/" + PlayRequestJson.PARTICIPANT_ID + "/accept")
                    && host && "pending".equals(participantStatus)) {
                participantStatus = "accepted";
                if (accepted() >= spots) {
                    status = "full";
                }
                return json(200, view(true));
            }
            if (method.equals("POST") && action.equals("/withdraw") && !host && participantStatus != null) {
                if ("accepted".equals(participantStatus) && status.equals("full")) {
                    status = "open";
                }
                participantStatus = "withdrawn";
                return json(200, view(false));
            }
            return problem(404, "Play request not found.");
        }

        private void store(JsonObject update) {
            sportId = string(update, "sport_id");
            title = string(update, "title").trim();
            description = string(update, "description");
            startsAt = string(update, "starts_at");
            endsAt = string(update, "ends_at");
            spots = update.get("spots_needed").getAsInt();
            latitude = update.get("latitude").getAsBigDecimal();
            longitude = update.get("longitude").getAsBigDecimal();
            minSkill = string(update, "min_skill_level");
            maxSkill = string(update, "max_skill_level");
            locationName = string(update, "location_name");
        }

        /** Like the backend: values are compared, not their text, so 10.80 equals 10.8. */
        private boolean matchingChanged(JsonObject update) {
            return !sportId.equals(string(update, "sport_id"))
                    || !title.equals(string(update, "title").trim())
                    || !startsAt.equals(string(update, "starts_at"))
                    || !endsAt.equals(string(update, "ends_at"))
                    || spots != update.get("spots_needed").getAsInt()
                    || latitude.compareTo(update.get("latitude").getAsBigDecimal()) != 0
                    || longitude.compareTo(update.get("longitude").getAsBigDecimal()) != 0
                    || !equal(minSkill, string(update, "min_skill_level"))
                    || !equal(maxSkill, string(update, "max_skill_level"));
        }

        private int accepted() {
            return "accepted".equals(participantStatus) ? 1 : 0;
        }

        private String participantsJson() {
            return participantStatus == null ? "[]" : "[" + PlayRequestJson.participant(participantStatus) + "]";
        }

        private String view(boolean host) {
            return "{\"id\":\"" + PlayRequestJson.REQUEST_ID + "\",\"sport_id\":\"" + sportId + "\","
                    + "\"sport_name\":\"Badminton\",\"sport_slug\":\"badminton\","
                    + "\"title\":" + quote(title) + ",\"description\":" + quote(description) + ","
                    + "\"starts_at_utc\":" + quote(startsAt) + ",\"ends_at_utc\":" + quote(endsAt) + ","
                    + "\"spots_needed\":" + spots + ",\"accepted_count\":" + accepted() + ","
                    + "\"location_name\":" + quote(locationName) + ","
                    + "\"min_skill_level\":" + quote(minSkill) + ",\"max_skill_level\":" + quote(maxSkill) + ","
                    + "\"status\":\"" + status + "\","
                    + "\"host\":{\"display_name\":\"Hana\",\"skill_level\":\"advanced\"},"
                    + "\"my_participant_status\":" + (host ? "null" : quote(participantStatus)) + ","
                    + "\"participants\":" + (host ? participantsJson() : "[]") + ","
                    + (host ? "\"latitude\":" + latitude.toPlainString() + ",\"longitude\":" + longitude.toPlainString() + "," : "")
                    + "\"created_at_utc\":\"2099-10-01T02:00:00Z\",\"updated_at_utc\":\"2099-10-01T02:00:00Z\"}";
        }

        @Nullable
        private static String string(JsonObject object, String name) {
            JsonElement element = object.get(name);
            return element == null || element.isJsonNull() ? null : element.getAsString();
        }

        private static boolean equal(@Nullable String a, @Nullable String b) {
            return a == null ? b == null : a.equals(b);
        }

        private static String quote(@Nullable String value) {
            return value == null ? "null" : "\"" + value + "\"";
        }

        private static MockResponse json(int code, String body) {
            return new MockResponse().setResponseCode(code).addHeader("Content-Type", "application/json").setBody(body);
        }

        private static MockResponse problem(int code, String title) {
            return new MockResponse().setResponseCode(code).addHeader("Content-Type", "application/problem+json")
                    .setBody("{\"title\":\"" + title + "\",\"status\":" + code + "}");
        }
    }
}
