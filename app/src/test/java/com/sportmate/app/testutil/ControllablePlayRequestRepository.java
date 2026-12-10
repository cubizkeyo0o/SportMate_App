package com.sportmate.app.testutil;

import androidx.annotation.Nullable;

import com.sportmate.app.domain.common.Cancellable;
import com.sportmate.app.domain.common.ResultCallback;
import com.sportmate.app.domain.model.ParticipantStatus;
import com.sportmate.app.domain.model.PlayRequest;
import com.sportmate.app.domain.model.PlayRequestPage;
import com.sportmate.app.domain.model.PlayRequestParticipant;
import com.sportmate.app.domain.model.PlayRequestStatus;
import com.sportmate.app.domain.model.SkillLevel;
import com.sportmate.app.domain.repository.PlayRequestRepository;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Records calls and keeps each callback so a test can complete it. Used for ViewModel state tests;
 * HTTP behaviour is covered against MockWebServer.
 */
public final class ControllablePlayRequestRepository implements PlayRequestRepository {
    public final List<String> calls = new ArrayList<>();
    public int cancelled;

    public String lastId;
    public String lastParticipantId;
    public String lastSportId;
    public String lastStartsFromUtc;
    public String lastStartsToUtc;
    public Double lastLatitudeFilter;
    public Double lastLongitudeFilter;
    public Double lastRadiusKm;
    public int lastPage;
    public int lastPageSize;
    public Submission lastSubmission;

    public ResultCallback<PlayRequestPage> pageCallback;
    public ResultCallback<PlayRequest> requestCallback;
    public ResultCallback<PlayRequest> getCallback;
    public ResultCallback<List<PlayRequestParticipant>> participantsCallback;

    /** The values sent by create or update. */
    public static final class Submission {
        public String sportId;
        public String title;
        public String description;
        public long startsAtUtcMillis;
        public long endsAtUtcMillis;
        public int spotsNeeded;
        public double latitude;
        public double longitude;
        public String minSkillLevel;
        public String maxSkillLevel;
        public String locationName;
    }

    // --- Domain fixtures matching PlayRequestJson ---

    public static PlayRequest request(
            PlayRequestStatus status,
            boolean host,
            @Nullable ParticipantStatus myStatus,
            List<PlayRequestParticipant> participants) {
        return request(status, host, myStatus, participants, PlayRequestJson.START, PlayRequestJson.END);
    }

    public static PlayRequest request(
            PlayRequestStatus status,
            boolean host,
            @Nullable ParticipantStatus myStatus,
            List<PlayRequestParticipant> participants,
            long start,
            long end) {
        return new PlayRequest(PlayRequestJson.REQUEST_ID, PlayRequestJson.SPORT_ID, "Badminton", "badminton",
                "Evening doubles", "Bring a racket", start, end, 2, 0,
                "District 1 hall", SkillLevel.INTERMEDIATE, SkillLevel.ADVANCED, status, "Hana", SkillLevel.ADVANCED,
                myStatus, participants, host ? 10.776889 : null, host ? 106.700806 : null,
                PlayRequestJson.START - 3 * 24 * 3_600_000L, PlayRequestJson.START - 3 * 24 * 3_600_000L);
    }

    public static PlayRequest hostRequest(PlayRequestStatus status, PlayRequestParticipant... participants) {
        List<PlayRequestParticipant> list = new ArrayList<>();
        Collections.addAll(list, participants);
        return request(status, true, null, list);
    }

    public static PlayRequest playerRequest(PlayRequestStatus status, @Nullable ParticipantStatus myStatus) {
        return request(status, false, myStatus, Collections.emptyList());
    }

    public static PlayRequestParticipant participant(ParticipantStatus status) {
        return new PlayRequestParticipant(PlayRequestJson.PARTICIPANT_ID, "Minh", SkillLevel.INTERMEDIATE, status,
                PlayRequestJson.START - 24 * 3_600_000L);
    }

    public static PlayRequestPage page(int page, int pageSize, int totalCount, PlayRequest... items) {
        List<PlayRequest> list = new ArrayList<>();
        Collections.addAll(list, items);
        return new PlayRequestPage(list, page, pageSize, totalCount);
    }

    public int count(String call) {
        return Collections.frequency(calls, call);
    }

    @Override
    public Cancellable discover(
            @Nullable String sportId,
            @Nullable String startsFromUtc,
            @Nullable String startsToUtc,
            @Nullable Double latitude,
            @Nullable Double longitude,
            @Nullable Double radiusKm,
            int page,
            int pageSize,
            ResultCallback<PlayRequestPage> callback) {
        calls.add("discover");
        lastSportId = sportId;
        lastStartsFromUtc = startsFromUtc;
        lastStartsToUtc = startsToUtc;
        lastLatitudeFilter = latitude;
        lastLongitudeFilter = longitude;
        lastRadiusKm = radiusKm;
        lastPage = page;
        lastPageSize = pageSize;
        pageCallback = callback;
        return () -> cancelled++;
    }

    @Override
    public Cancellable create(
            String sportId,
            String title,
            @Nullable String description,
            long startsAtUtcMillis,
            long endsAtUtcMillis,
            int spotsNeeded,
            double latitude,
            double longitude,
            @Nullable String minSkillLevel,
            @Nullable String maxSkillLevel,
            @Nullable String locationName,
            ResultCallback<PlayRequest> callback) {
        calls.add("create");
        lastSubmission = submission(sportId, title, description, startsAtUtcMillis, endsAtUtcMillis, spotsNeeded,
                latitude, longitude, minSkillLevel, maxSkillLevel, locationName);
        requestCallback = callback;
        return () -> cancelled++;
    }

    @Override
    public Cancellable update(
            String id,
            String sportId,
            String title,
            @Nullable String description,
            long startsAtUtcMillis,
            long endsAtUtcMillis,
            int spotsNeeded,
            double latitude,
            double longitude,
            @Nullable String minSkillLevel,
            @Nullable String maxSkillLevel,
            @Nullable String locationName,
            ResultCallback<PlayRequest> callback) {
        calls.add("update");
        lastId = id;
        lastSubmission = submission(sportId, title, description, startsAtUtcMillis, endsAtUtcMillis, spotsNeeded,
                latitude, longitude, minSkillLevel, maxSkillLevel, locationName);
        requestCallback = callback;
        return () -> cancelled++;
    }

    @Override
    public Cancellable get(String id, ResultCallback<PlayRequest> callback) {
        calls.add("get");
        lastId = id;
        getCallback = callback;
        return () -> cancelled++;
    }

    @Override
    public Cancellable getMine(int page, int pageSize, ResultCallback<PlayRequestPage> callback) {
        calls.add("getMine");
        lastPage = page;
        lastPageSize = pageSize;
        pageCallback = callback;
        return () -> cancelled++;
    }

    @Override
    public Cancellable getMyParticipations(int page, int pageSize, ResultCallback<PlayRequestPage> callback) {
        calls.add("getMyParticipations");
        lastPage = page;
        lastPageSize = pageSize;
        pageCallback = callback;
        return () -> cancelled++;
    }

    @Override
    public Cancellable getParticipants(String id, ResultCallback<List<PlayRequestParticipant>> callback) {
        calls.add("getParticipants");
        lastId = id;
        participantsCallback = callback;
        return () -> cancelled++;
    }

    @Override
    public Cancellable join(String id, ResultCallback<PlayRequest> callback) {
        return action("join", id, null, callback);
    }

    @Override
    public Cancellable withdraw(String id, ResultCallback<PlayRequest> callback) {
        return action("withdraw", id, null, callback);
    }

    @Override
    public Cancellable accept(String id, String participantId, ResultCallback<PlayRequest> callback) {
        return action("accept", id, participantId, callback);
    }

    @Override
    public Cancellable reject(String id, String participantId, ResultCallback<PlayRequest> callback) {
        return action("reject", id, participantId, callback);
    }

    @Override
    public Cancellable cancel(String id, ResultCallback<PlayRequest> callback) {
        return action("cancel", id, null, callback);
    }

    @Override
    public Cancellable complete(String id, ResultCallback<PlayRequest> callback) {
        return action("complete", id, null, callback);
    }

    private Cancellable action(String name, String id, @Nullable String participantId, ResultCallback<PlayRequest> callback) {
        calls.add(name);
        lastId = id;
        lastParticipantId = participantId;
        requestCallback = callback;
        return () -> cancelled++;
    }

    private static Submission submission(
            String sportId, String title, @Nullable String description, long start, long end, int spots,
            double latitude, double longitude, @Nullable String min, @Nullable String max, @Nullable String locationName) {
        Submission submission = new Submission();
        submission.sportId = sportId;
        submission.title = title;
        submission.description = description;
        submission.startsAtUtcMillis = start;
        submission.endsAtUtcMillis = end;
        submission.spotsNeeded = spots;
        submission.latitude = latitude;
        submission.longitude = longitude;
        submission.minSkillLevel = min;
        submission.maxSkillLevel = max;
        submission.locationName = locationName;
        return submission;
    }
}
