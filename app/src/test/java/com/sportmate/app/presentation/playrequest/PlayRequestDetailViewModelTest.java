package com.sportmate.app.presentation.playrequest;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;

import com.sportmate.app.domain.common.AppError;
import com.sportmate.app.domain.model.ParticipantStatus;
import com.sportmate.app.domain.model.PlayRequest;
import com.sportmate.app.domain.model.PlayRequestStatus;
import com.sportmate.app.presentation.common.UiState;
import com.sportmate.app.testutil.ControllablePlayRequestRepository;
import com.sportmate.app.testutil.PlayRequestJson;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;

import java.util.Collections;

public class PlayRequestDetailViewModelTest {
    @Rule
    public InstantTaskExecutorRule instantTaskExecutorRule = new InstantTaskExecutorRule();

    private final ControllablePlayRequestRepository requests = new ControllablePlayRequestRepository();
    private PlayRequestDetailViewModel viewModel;

    @Before
    public void setUp() {
        viewModel = new PlayRequestDetailViewModel(requests);
    }

    @Test
    public void hostSeesTheParticipantList() {
        viewModel.load(PlayRequestJson.REQUEST_ID);
        assertEquals(PlayRequestJson.REQUEST_ID, requests.lastId);
        assertEquals(UiState.Status.LOADING, viewModel.getRequest().getValue().getStatus());

        requests.getCallback.onSuccess(ControllablePlayRequestRepository.hostRequest(PlayRequestStatus.OPEN));

        assertEquals(UiState.Status.SUCCESS, viewModel.getRequest().getValue().getStatus());
        assertEquals(1, requests.count("getParticipants"));
        assertEquals(UiState.Status.LOADING, viewModel.getParticipants().getValue().getStatus());

        requests.participantsCallback.onSuccess(Collections.singletonList(
                ControllablePlayRequestRepository.participant(ParticipantStatus.PENDING)));

        assertEquals("Minh", viewModel.getParticipants().getValue().getData().get(0).getDisplayName());
    }

    @Test
    public void otherPlayersDoNotRequestTheParticipantList() {
        viewModel.load(PlayRequestJson.REQUEST_ID);

        requests.getCallback.onSuccess(ControllablePlayRequestRepository.playerRequest(PlayRequestStatus.OPEN, null));

        // Only the host may list participants; other viewers see the accepted count only.
        assertEquals(0, requests.count("getParticipants"));
        assertTrue(viewModel.getParticipants().getValue().getData().isEmpty());
    }

    @Test
    public void loadFailureIsReportedAndCanBeRetried() {
        viewModel.load(PlayRequestJson.REQUEST_ID);
        requests.getCallback.onError(new AppError(AppError.Kind.NOT_FOUND, 404, "Play request not found.", null));

        assertEquals(AppError.Kind.NOT_FOUND, viewModel.getRequest().getValue().getError().getKind());

        viewModel.load(PlayRequestJson.REQUEST_ID);
        assertEquals(2, requests.count("get"));
    }

    @Test
    public void actionsBeforeLoadingAreIgnored() {
        viewModel.performAction(PlayRequestDetailViewModel.Action.JOIN, null);

        assertEquals(0, requests.calls.size());
        assertNull(viewModel.getAction().getValue());
    }

    @Test
    public void joinRunsThenReloadsTheRequest() {
        loadAsPlayer();

        viewModel.performAction(PlayRequestDetailViewModel.Action.JOIN, null);

        assertEquals(1, requests.count("join"));
        assertEquals(PlayRequestJson.REQUEST_ID, requests.lastId);
        assertEquals(UiState.Status.LOADING, viewModel.getAction().getValue().getStatus());

        requests.requestCallback.onSuccess(
                ControllablePlayRequestRepository.playerRequest(PlayRequestStatus.OPEN, ParticipantStatus.PENDING));

        assertEquals(UiState.Status.SUCCESS, viewModel.getAction().getValue().getStatus());
        // The backend's current state is reloaded rather than inferred.
        assertEquals(2, requests.count("get"));
    }

    @Test
    public void eachActionCallsItsEndpoint() {
        loadAsHost();

        viewModel.performAction(PlayRequestDetailViewModel.Action.WITHDRAW, null);
        viewModel.performAction(PlayRequestDetailViewModel.Action.CANCEL, null);
        viewModel.performAction(PlayRequestDetailViewModel.Action.COMPLETE, null);
        viewModel.performAction(PlayRequestDetailViewModel.Action.ACCEPT, PlayRequestJson.PARTICIPANT_ID);
        assertEquals(PlayRequestJson.PARTICIPANT_ID, requests.lastParticipantId);
        viewModel.performAction(PlayRequestDetailViewModel.Action.REJECT, PlayRequestJson.PARTICIPANT_ID);
        assertEquals(PlayRequestJson.PARTICIPANT_ID, requests.lastParticipantId);

        assertEquals(1, requests.count("withdraw"));
        assertEquals(1, requests.count("cancel"));
        assertEquals(1, requests.count("complete"));
        assertEquals(1, requests.count("accept"));
        assertEquals(1, requests.count("reject"));
        // Starting an action cancels the one still in flight.
        assertEquals(4, requests.cancelled);
    }

    @Test
    public void actionFailureShowsTheBackendReasonWithoutReloading() {
        loadAsHost();
        viewModel.performAction(PlayRequestDetailViewModel.Action.ACCEPT, PlayRequestJson.PARTICIPANT_ID);

        requests.requestCallback.onError(new AppError(AppError.Kind.CONFLICT, 409,
                "This play request has no remaining spots.", null));

        UiState<PlayRequest> action = viewModel.getAction().getValue();
        assertEquals(UiState.Status.ERROR, action.getStatus());
        assertEquals("This play request has no remaining spots.", action.getError().getMessage());
        assertEquals(1, requests.count("get"));
    }

    @Test
    public void clearingCancelsPendingCalls() {
        viewModel.load(PlayRequestJson.REQUEST_ID);

        viewModel.onCleared();

        assertEquals(1, requests.cancelled);
    }

    private void loadAsHost() {
        viewModel.load(PlayRequestJson.REQUEST_ID);
        requests.getCallback.onSuccess(ControllablePlayRequestRepository.hostRequest(PlayRequestStatus.OPEN,
                ControllablePlayRequestRepository.participant(ParticipantStatus.PENDING)));
    }

    private void loadAsPlayer() {
        viewModel.load(PlayRequestJson.REQUEST_ID);
        requests.getCallback.onSuccess(ControllablePlayRequestRepository.playerRequest(PlayRequestStatus.OPEN, null));
    }
}
