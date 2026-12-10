package com.sportmate.app.presentation.playrequest;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;
import androidx.lifecycle.SavedStateHandle;

import com.sportmate.app.R;
import com.sportmate.app.domain.common.AppError;
import com.sportmate.app.domain.model.ParticipantStatus;
import com.sportmate.app.domain.model.PlayRequest;
import com.sportmate.app.domain.model.PlayRequestStatus;
import com.sportmate.app.domain.model.SkillLevel;
import com.sportmate.app.domain.model.Sport;
import com.sportmate.app.domain.model.UserSportProfile;
import com.sportmate.app.presentation.common.Event;
import com.sportmate.app.presentation.common.UiState;
import com.sportmate.app.presentation.common.UiText;
import com.sportmate.app.testutil.ControllablePlayRequestRepository;
import com.sportmate.app.testutil.ControllableProfileRepositories;
import com.sportmate.app.testutil.PlayRequestJson;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

public class EditPlayRequestViewModelTest {
    private static final String TENNIS_ID = PlayRequestJson.OTHER_SPORT_ID;

    @Rule
    public InstantTaskExecutorRule instantTaskExecutorRule = new InstantTaskExecutorRule();

    private final ControllablePlayRequestRepository requests = new ControllablePlayRequestRepository();
    private final ControllableProfileRepositories.SportProfiles profiles = new ControllableProfileRepositories.SportProfiles();
    private EditPlayRequestViewModel viewModel;

    @Before
    public void setUp() {
        viewModel = new EditPlayRequestViewModel(requests, profiles,
                new SavedStateHandle(Collections.singletonMap(EditPlayRequestViewModel.ARG_REQUEST_ID,
                        PlayRequestJson.REQUEST_ID)));
    }

    // --- Loading ---

    @Test
    public void openRequestWithoutParticipantsOffersTheHostsActiveSports() {
        assertEquals(PlayRequestJson.REQUEST_ID, requests.lastId);
        assertEquals(UiState.Status.LOADING, optionsStatus());

        requests.getCallback.onSuccess(ControllablePlayRequestRepository.hostRequest(PlayRequestStatus.OPEN));
        assertEquals(1, profiles.listCalls);
        profiles.listCallback.onSuccess(Arrays.asList(
                ControllableProfileRepositories.profile(TENNIS_ID, "Tennis", SkillLevel.BEGINNER),
                ControllableProfileRepositories.profile(PlayRequestJson.SPORT_ID, "Badminton", SkillLevel.ADVANCED),
                new UserSportProfile(ControllableProfileRepositories.sport("s-old", "Squash"), false, SkillLevel.EXPERT)));

        EditPlayRequestViewModel.Options options = options();
        assertFalse(options.matchingLocked);
        // The request's sport first, then other active sports in the host's profile.
        assertEquals(Arrays.asList(PlayRequestJson.SPORT_ID, TENNIS_ID), ids(options.sports));
        assertNull(viewModel.getError().getValue());
    }

    @Test
    public void anyParticipantRecordLocksTheMatchingDetails() {
        for (ParticipantStatus status : new ParticipantStatus[] {
                ParticipantStatus.PENDING, ParticipantStatus.ACCEPTED,
                ParticipantStatus.REJECTED, ParticipantStatus.WITHDRAWN}) {
            PlayRequest request = ControllablePlayRequestRepository.hostRequest(PlayRequestStatus.OPEN,
                    ControllablePlayRequestRepository.participant(status));
            assertTrue(status.name(), EditPlayRequestViewModel.isMatchingLocked(request));
        }
        assertFalse(EditPlayRequestViewModel.isMatchingLocked(
                ControllablePlayRequestRepository.hostRequest(PlayRequestStatus.OPEN)));

        loadLocked(ParticipantStatus.WITHDRAWN);

        assertTrue(options().matchingLocked);
        // The sport cannot change, so the host's profiles are not loaded.
        assertEquals(0, profiles.listCalls);
        assertEquals(Collections.singletonList(PlayRequestJson.SPORT_ID), ids(options().sports));
    }

    @Test
    public void onlyTheHostCanEditAndOnlyOpenOrFullRequests() {
        assertTrue(EditPlayRequestViewModel.canEdit(ControllablePlayRequestRepository.hostRequest(PlayRequestStatus.OPEN)));
        assertTrue(EditPlayRequestViewModel.canEdit(ControllablePlayRequestRepository.hostRequest(PlayRequestStatus.FULL)));
        assertFalse(EditPlayRequestViewModel.canEdit(ControllablePlayRequestRepository.hostRequest(PlayRequestStatus.CANCELLED)));
        assertFalse(EditPlayRequestViewModel.canEdit(ControllablePlayRequestRepository.hostRequest(PlayRequestStatus.COMPLETED)));
        assertFalse(EditPlayRequestViewModel.canEdit(
                ControllablePlayRequestRepository.playerRequest(PlayRequestStatus.OPEN, null)));
    }

    @Test
    public void anotherHostsRequestIsNotFound() {
        requests.getCallback.onSuccess(ControllablePlayRequestRepository.playerRequest(PlayRequestStatus.OPEN, null));

        assertEquals(AppError.Kind.NOT_FOUND, viewModel.getOptions().getValue().getError().getKind());
        assertEquals(0, profiles.listCalls);
    }

    @Test
    public void cancelledRequestIsShownButCannotBeSaved() {
        requests.getCallback.onSuccess(ControllablePlayRequestRepository.hostRequest(PlayRequestStatus.CANCELLED));

        assertEquals(UiState.Status.SUCCESS, optionsStatus());
        assertEquals(UiText.of(R.string.play_edit_not_editable), viewModel.getError().getValue());

        viewModel.save(unchanged(options().request));

        assertEquals(0, requests.count("update"));
    }

    @Test
    public void loadFailuresCanBeRetried() {
        viewModel.retry();
        assertEquals("retry is only for a failed load", 1, requests.count("get"));

        requests.getCallback.onError(AppError.of(AppError.Kind.NETWORK));
        viewModel.retry();
        assertEquals(2, requests.count("get"));

        requests.getCallback.onSuccess(ControllablePlayRequestRepository.hostRequest(PlayRequestStatus.OPEN));
        profiles.listCallback.onError(AppError.of(AppError.Kind.NETWORK));
        assertEquals(UiState.Status.ERROR, optionsStatus());
        viewModel.retry();
        assertEquals(3, requests.count("get"));
    }

    // --- Saving with locked matching details ---

    @Test
    public void lockedRequestSendsTheOriginalMatchingDetailsWithTheNewText() {
        loadLocked(ParticipantStatus.PENDING);
        PlayRequest original = options().request;
        EditPlayRequestViewModel.Input input = unchanged(original);
        // Even if the form sent other matching values, they are not used.
        input.sportId = TENNIS_ID;
        input.title = "Changed";
        input.spots = "5";
        input.latitude = "1";
        input.longitude = "2";
        input.startsAtUtcMillis += 3_600_000L;
        input.endsAtUtcMillis += 3_600_000L;
        input.minSkillLevel = null;
        input.maxSkillLevel = SkillLevel.EXPERT;
        input.description = "  Doubles, bring water  ";
        input.locationName = "";

        viewModel.save(input);

        assertEquals(1, requests.count("update"));
        assertEquals(PlayRequestJson.REQUEST_ID, requests.lastId);
        ControllablePlayRequestRepository.Submission sent = requests.lastSubmission;
        assertEquals(PlayRequestJson.SPORT_ID, sent.sportId);
        assertEquals("Evening doubles", sent.title);
        assertEquals(PlayRequestJson.START, sent.startsAtUtcMillis);
        assertEquals(PlayRequestJson.END, sent.endsAtUtcMillis);
        assertEquals(2, sent.spotsNeeded);
        assertEquals(10.776889, sent.latitude, 0);
        assertEquals(106.700806, sent.longitude, 0);
        assertEquals("intermediate", sent.minSkillLevel);
        assertEquals("advanced", sent.maxSkillLevel);
        assertEquals("Doubles, bring water", sent.description);
        // An emptied location name clears it.
        assertNull(sent.locationName);
    }

    @Test
    public void lockedRequestCanBeSavedAfterItsStartTime() {
        requests.getCallback.onSuccess(ControllablePlayRequestRepository.request(PlayRequestStatus.FULL, true, null,
                Collections.singletonList(ControllablePlayRequestRepository.participant(ParticipantStatus.ACCEPTED)),
                1_000_000L, 2_000_000L));

        viewModel.save(unchanged(options().request));

        assertEquals(1, requests.count("update"));
        assertEquals(1_000_000L, requests.lastSubmission.startsAtUtcMillis);
    }

    // --- Saving with editable matching details ---

    @Test
    public void unlockedRequestSendsTheChangedDetails() {
        loadUnlocked();
        EditPlayRequestViewModel.Input input = unchanged(options().request);
        input.sportId = TENNIS_ID;
        input.title = " Morning singles ";
        input.spots = "3";
        input.latitude = "10.8";
        input.minSkillLevel = null;
        input.startsAtUtcMillis = PlayRequestJson.START + 3_600_000L;

        viewModel.save(input);

        ControllablePlayRequestRepository.Submission sent = requests.lastSubmission;
        assertEquals(TENNIS_ID, sent.sportId);
        assertEquals("Morning singles", sent.title);
        assertEquals(3, sent.spotsNeeded);
        assertEquals(10.8, sent.latitude, 0);
        assertEquals(106.700806, sent.longitude, 0);
        assertNull(sent.minSkillLevel);
        assertEquals("advanced", sent.maxSkillLevel);
        assertEquals(PlayRequestJson.START + 3_600_000L, sent.startsAtUtcMillis);
        assertEquals(PlayRequestJson.END, sent.endsAtUtcMillis);
        assertTrue(viewModel.getSaving().getValue());
    }

    @Test
    public void coordinatesThatOnlyDifferInFormattingCountAsUnchanged() {
        requests.getCallback.onSuccess(ControllablePlayRequestRepository.request(PlayRequestStatus.OPEN, true, null,
                Collections.emptyList(), 1_000_000L, 2_000_000L));
        profiles.listCallback.onSuccess(Collections.emptyList());
        EditPlayRequestViewModel.Input input = unchanged(options().request);
        input.latitude = "10.7768890";
        input.longitude = " 106.700806 ";

        viewModel.save(input);

        // Nothing that matters for matching changed, so the past start time is not a problem.
        assertEquals(1, requests.count("update"));
    }

    @Test
    public void invalidValuesAreNotSent() {
        loadUnlocked();
        String[][] cases = {
                {"title", ""},
                {"title", repeat('a', 151)},
                {"spots", "0"},
                {"spots", "256"},
                {"spots", "two"},
                {"latitude", "90.5"},
                {"latitude", ""},
                {"longitude", "-180.1"},
                {"longitude", "106.7008061"},
                {"sport", "not-offered"},
        };
        for (String[] invalid : cases) {
            EditPlayRequestViewModel.Input input = unchanged(options().request);
            switch (invalid[0]) {
                case "title": input.title = invalid[1]; break;
                case "spots": input.spots = invalid[1]; break;
                case "latitude": input.latitude = invalid[1]; break;
                case "longitude": input.longitude = invalid[1]; break;
                default: input.sportId = invalid[1]; break;
            }
            viewModel.save(input);
            assertEquals(invalid[0] + "=" + invalid[1], UiText.of(R.string.play_create_validation),
                    viewModel.getError().getValue());
        }

        EditPlayRequestViewModel.Input unordered = unchanged(options().request);
        unordered.minSkillLevel = SkillLevel.EXPERT;
        unordered.maxSkillLevel = SkillLevel.BEGINNER;
        viewModel.save(unordered);
        assertEquals(UiText.of(R.string.play_create_validation), viewModel.getError().getValue());

        EditPlayRequestViewModel.Input backwards = unchanged(options().request);
        backwards.endsAtUtcMillis = backwards.startsAtUtcMillis;
        viewModel.save(backwards);
        assertEquals(UiText.of(R.string.play_end_after_start), viewModel.getError().getValue());

        assertEquals(0, requests.count("update"));
    }

    @Test
    public void changedMatchingDetailsNeedAFutureStart() {
        requests.getCallback.onSuccess(ControllablePlayRequestRepository.request(PlayRequestStatus.OPEN, true, null,
                Collections.emptyList(), 1_000_000L, 2_000_000L));
        profiles.listCallback.onSuccess(Collections.emptyList());

        EditPlayRequestViewModel.Input changed = unchanged(options().request);
        changed.spots = "4";
        viewModel.save(changed);

        assertEquals(UiText.of(R.string.play_start_in_future), viewModel.getError().getValue());
        assertEquals(0, requests.count("update"));

        // Description and location name alone can still be changed.
        EditPlayRequestViewModel.Input textOnly = unchanged(options().request);
        textOnly.description = "Moved indoors";
        viewModel.save(textOnly);

        assertEquals(1, requests.count("update"));
        assertNull(viewModel.getError().getValue());
    }

    // --- Results ---

    @Test
    public void successFiresOnceAndIgnoresRepeatedSaves() {
        loadUnlocked();

        viewModel.save(unchanged(options().request));
        viewModel.save(unchanged(options().request));
        assertEquals(1, requests.count("update"));

        requests.requestCallback.onSuccess(ControllablePlayRequestRepository.hostRequest(PlayRequestStatus.OPEN));

        assertFalse(viewModel.getSaving().getValue());
        Event<PlayRequest> saved = viewModel.getSaved().getValue();
        assertEquals(PlayRequestJson.REQUEST_ID, saved.getContentIfNotHandled().getId());
        assertNull(saved.getContentIfNotHandled());
    }

    @Test
    public void conflictShowsTheBackendReasonAndReloadsTheRequest() {
        loadUnlocked();
        viewModel.save(unchanged(options().request));

        requests.requestCallback.onError(new AppError(AppError.Kind.CONFLICT, 409,
                "Matching details cannot be changed after a participant has requested to join.", null));

        assertFalse(viewModel.getSaving().getValue());
        assertEquals(UiText.raw("Matching details cannot be changed after a participant has requested to join."),
                viewModel.getError().getValue());
        assertEquals(2, requests.count("get"));
        assertEquals(UiState.Status.LOADING, optionsStatus());

        // Someone asked to join in the meantime: the reloaded form is locked and keeps the reason shown.
        requests.getCallback.onSuccess(ControllablePlayRequestRepository.hostRequest(PlayRequestStatus.OPEN,
                ControllablePlayRequestRepository.participant(ParticipantStatus.PENDING)));
        assertTrue(options().matchingLocked);
        assertEquals(UiText.raw("Matching details cannot be changed after a participant has requested to join."),
                viewModel.getError().getValue());
    }

    @Test
    public void validationFailureShowsTheBackendReasonWithoutReloading() {
        loadUnlocked();
        viewModel.save(unchanged(options().request));

        requests.requestCallback.onError(new AppError(AppError.Kind.VALIDATION, 400, "Start time must be in the future.",
                null));

        assertEquals(UiText.raw("Start time must be in the future."), viewModel.getError().getValue());
        assertEquals(1, requests.count("get"));
    }

    @Test
    public void coordinatesAreShownAsPlainDecimals() {
        assertEquals("10.776889", EditPlayRequestViewModel.coordinateText(10.776889));
        assertEquals("106", EditPlayRequestViewModel.coordinateText(106.0));
        assertEquals("0.0001", EditPlayRequestViewModel.coordinateText(0.0001));
        assertEquals("-33.8", EditPlayRequestViewModel.coordinateText(-33.8));
        assertEquals("", EditPlayRequestViewModel.coordinateText(null));
    }

    @Test
    public void clearingCancelsPendingCalls() {
        viewModel.onCleared();

        assertEquals(1, requests.cancelled);
    }

    private void loadUnlocked() {
        requests.getCallback.onSuccess(ControllablePlayRequestRepository.hostRequest(PlayRequestStatus.OPEN));
        profiles.listCallback.onSuccess(Arrays.asList(
                ControllableProfileRepositories.profile(PlayRequestJson.SPORT_ID, "Badminton", SkillLevel.ADVANCED),
                ControllableProfileRepositories.profile(TENNIS_ID, "Tennis", SkillLevel.BEGINNER)));
    }

    private void loadLocked(ParticipantStatus participantStatus) {
        requests.getCallback.onSuccess(ControllablePlayRequestRepository.hostRequest(PlayRequestStatus.OPEN,
                ControllablePlayRequestRepository.participant(participantStatus)));
    }

    /** The form as the screen fills it from the request. */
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

    private EditPlayRequestViewModel.Options options() {
        return viewModel.getOptions().getValue().getData();
    }

    private UiState.Status optionsStatus() {
        return viewModel.getOptions().getValue().getStatus();
    }

    private static List<String> ids(List<Sport> sports) {
        String[] ids = new String[sports.size()];
        for (int i = 0; i < ids.length; i++) {
            ids[i] = sports.get(i).getId();
        }
        return Arrays.asList(ids);
    }

    private static String repeat(char c, int count) {
        char[] chars = new char[count];
        Arrays.fill(chars, c);
        return new String(chars);
    }
}
