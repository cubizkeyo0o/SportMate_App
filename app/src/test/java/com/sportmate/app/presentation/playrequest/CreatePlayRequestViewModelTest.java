package com.sportmate.app.presentation.playrequest;

import static org.junit.Assert.assertEquals;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;

import com.sportmate.app.domain.common.AppError;
import com.sportmate.app.domain.model.PlayRequestStatus;
import com.sportmate.app.domain.model.SkillLevel;
import com.sportmate.app.domain.model.UserSportProfile;
import com.sportmate.app.presentation.common.UiState;
import com.sportmate.app.testutil.ControllablePlayRequestRepository;
import com.sportmate.app.testutil.ControllableProfileRepositories;
import com.sportmate.app.testutil.PlayRequestJson;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;

import java.util.Arrays;
import java.util.List;

public class CreatePlayRequestViewModelTest {
    @Rule
    public InstantTaskExecutorRule instantTaskExecutorRule = new InstantTaskExecutorRule();

    private final ControllableProfileRepositories.SportProfiles profiles = new ControllableProfileRepositories.SportProfiles();
    private final ControllablePlayRequestRepository requests = new ControllablePlayRequestRepository();
    private CreatePlayRequestViewModel viewModel;

    @Before
    public void setUp() {
        viewModel = new CreatePlayRequestViewModel(profiles, requests);
    }

    @Test
    public void offersOnlyProfilesOfActiveSports() {
        assertEquals(1, profiles.listCalls);
        assertEquals(UiState.Status.LOADING, viewModel.getProfiles().getValue().getStatus());

        profiles.listCallback.onSuccess(Arrays.asList(
                ControllableProfileRepositories.profile(PlayRequestJson.SPORT_ID, "Badminton", SkillLevel.ADVANCED),
                new UserSportProfile(ControllableProfileRepositories.sport("s-old", "Squash"), false, SkillLevel.EXPERT)));

        // A request must belong to an active sport, and the host needs a profile for it.
        List<UserSportProfile> offered = viewModel.getProfiles().getValue().getData();
        assertEquals(1, offered.size());
        assertEquals("Badminton", offered.get(0).getSport().getName());
    }

    @Test
    public void profileFailureCanBeRetried() {
        viewModel.retryProfiles();
        assertEquals("retry is only for a failed load", 1, profiles.listCalls);

        profiles.listCallback.onError(AppError.of(AppError.Kind.NETWORK));
        assertEquals(UiState.Status.ERROR, viewModel.getProfiles().getValue().getStatus());

        viewModel.retryProfiles();

        assertEquals(2, profiles.listCalls);
    }

    @Test
    public void createSendsTheFormValues() {
        viewModel.create(ControllableProfileRepositories.sport(PlayRequestJson.SPORT_ID, "Badminton"),
                "Evening doubles", null, PlayRequestJson.START, PlayRequestJson.END, 2, 10.776889, 106.700806,
                "intermediate", null, "District 1 hall");

        assertEquals(1, requests.count("create"));
        ControllablePlayRequestRepository.Submission sent = requests.lastSubmission;
        assertEquals(PlayRequestJson.SPORT_ID, sent.sportId);
        assertEquals("Evening doubles", sent.title);
        assertEquals(null, sent.description);
        assertEquals(PlayRequestJson.START, sent.startsAtUtcMillis);
        assertEquals(PlayRequestJson.END, sent.endsAtUtcMillis);
        assertEquals(2, sent.spotsNeeded);
        assertEquals(10.776889, sent.latitude, 0);
        assertEquals(106.700806, sent.longitude, 0);
        assertEquals("intermediate", sent.minSkillLevel);
        assertEquals(null, sent.maxSkillLevel);
        assertEquals("District 1 hall", sent.locationName);
        assertEquals(UiState.Status.LOADING, viewModel.getCreated().getValue().getStatus());

        requests.requestCallback.onSuccess(ControllablePlayRequestRepository.hostRequest(PlayRequestStatus.OPEN));

        assertEquals(UiState.Status.SUCCESS, viewModel.getCreated().getValue().getStatus());
    }

    @Test
    public void createFailureKeepsTheBackendReason() {
        viewModel.create(ControllableProfileRepositories.sport(PlayRequestJson.SPORT_ID, "Badminton"),
                "Evening doubles", null, PlayRequestJson.START, PlayRequestJson.END, 2, 10.776889, 106.700806,
                null, null, null);

        requests.requestCallback.onError(new AppError(AppError.Kind.CONFLICT, 409,
                "Add a sport profile before creating a play request for this sport.", null));

        assertEquals("Add a sport profile before creating a play request for this sport.",
                viewModel.getCreated().getValue().getError().getMessage());
    }
}
