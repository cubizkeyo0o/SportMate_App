package com.sportmate.app.presentation.playrequest;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;

import com.sportmate.app.domain.common.AppError;
import com.sportmate.app.domain.model.PlayRequestPage;
import com.sportmate.app.domain.model.PlayRequestStatus;
import com.sportmate.app.presentation.common.UiState;
import com.sportmate.app.testutil.ControllablePlayRequestRepository;
import com.sportmate.app.testutil.ControllableProfileRepositories;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;

import java.util.Collections;

public class PlayRequestsViewModelTest {
    @Rule
    public InstantTaskExecutorRule instantTaskExecutorRule = new InstantTaskExecutorRule();

    private final ControllablePlayRequestRepository requests = new ControllablePlayRequestRepository();
    private final ControllableProfileRepositories.Sports sports = new ControllableProfileRepositories.Sports();
    private PlayRequestsViewModel viewModel;

    @Before
    public void setUp() {
        viewModel = new PlayRequestsViewModel(requests, sports);
    }

    @Test
    public void loadsSportsForTheFilterOnCreation() {
        assertEquals(1, sports.calls);
        assertEquals(UiState.Status.LOADING, viewModel.getSports().getValue().getStatus());

        sports.callback.onSuccess(Collections.singletonList(ControllableProfileRepositories.sport("s-1", "Badminton")));

        assertEquals("Badminton", viewModel.getSports().getValue().getData().get(0).getName());
        // Requests are loaded by the screen (refresh on resume), not on creation.
        assertEquals(0, requests.calls.size());
    }

    @Test
    public void refreshDiscoversTheFirstPageWithoutFilters() {
        viewModel.refresh();

        assertEquals(1, requests.count("discover"));
        assertEquals(1, requests.lastPage);
        assertEquals(20, requests.lastPageSize);
        assertNull(requests.lastSportId);
        assertNull(requests.lastLatitudeFilter);
        assertEquals(UiState.Status.LOADING, status());

        requests.pageCallback.onSuccess(ControllablePlayRequestRepository.page(1, 20, 1,
                ControllablePlayRequestRepository.playerRequest(PlayRequestStatus.OPEN, null)));

        assertEquals(UiState.Status.SUCCESS, status());
        assertEquals(1, viewModel.getResults().getValue().getData().getItems().size());
    }

    @Test
    public void filtersArePassedToDiscoveryAndRestartAtPageOne() {
        viewModel.setFilters("s-1", "2099-10-05T00:00:00Z", "2099-10-05T23:59:00Z", 10.77, 106.7, 5.0);

        assertEquals(1, requests.count("discover"));
        assertEquals("s-1", requests.lastSportId);
        assertEquals("2099-10-05T00:00:00Z", requests.lastStartsFromUtc);
        assertEquals("2099-10-05T23:59:00Z", requests.lastStartsToUtc);
        assertEquals(Double.valueOf(10.77), requests.lastLatitudeFilter);
        assertEquals(Double.valueOf(106.7), requests.lastLongitudeFilter);
        assertEquals(Double.valueOf(5.0), requests.lastRadiusKm);
        assertEquals(1, requests.lastPage);
    }

    @Test
    public void hostedAndJoinedModesUseTheirOwnLists() {
        viewModel.setMode(PlayRequestsViewModel.MODE_HOSTED);
        assertEquals(1, requests.count("getMine"));

        viewModel.setMode(PlayRequestsViewModel.MODE_HOSTED);
        assertEquals("choosing the current mode again does not reload", 1, requests.count("getMine"));

        viewModel.setMode(PlayRequestsViewModel.MODE_PARTICIPATING);
        assertEquals(1, requests.count("getMyParticipations"));
        // Switching cancels the previous mode's request so its result cannot overwrite the new list.
        assertEquals(1, requests.cancelled);

        // Discovery filters do not reload the hosted or joined lists.
        viewModel.setFilters("s-1", null, null, null, null, null);
        assertEquals(0, requests.count("discover"));

        viewModel.setMode(PlayRequestsViewModel.MODE_DISCOVER);
        assertEquals(1, requests.count("discover"));
        assertEquals("filters chosen earlier still apply", "s-1", requests.lastSportId);
    }

    @Test
    public void loadNextPageAppendsItemsUntilTheLastPage() {
        viewModel.refresh();
        requests.pageCallback.onSuccess(ControllablePlayRequestRepository.page(1, 20, 21,
                ControllablePlayRequestRepository.playerRequest(PlayRequestStatus.OPEN, null)));

        viewModel.loadNextPage();

        assertEquals(2, requests.lastPage);
        // The loaded items stay on screen while the next page loads.
        assertEquals(UiState.Status.SUCCESS, status());
        requests.pageCallback.onSuccess(ControllablePlayRequestRepository.page(2, 20, 21,
                ControllablePlayRequestRepository.playerRequest(PlayRequestStatus.FULL, null)));

        PlayRequestPage merged = viewModel.getResults().getValue().getData();
        assertEquals(2, merged.getItems().size());
        assertEquals(PlayRequestStatus.FULL, merged.getItems().get(1).getStatus());
        assertEquals(2, merged.getPage());

        viewModel.loadNextPage();
        assertEquals("no page after the last one", 2, requests.count("discover"));
    }

    @Test
    public void loadNextPageDoesNothingWhileLoading() {
        viewModel.refresh();

        viewModel.loadNextPage();

        assertEquals(1, requests.count("discover"));
    }

    @Test
    public void failureCanBeRetriedFromTheFirstPage() {
        viewModel.retry();
        assertEquals("retry is only for a failed load", 0, requests.calls.size());

        viewModel.refresh();
        requests.pageCallback.onError(AppError.of(AppError.Kind.NETWORK));
        assertEquals(AppError.Kind.NETWORK, viewModel.getResults().getValue().getError().getKind());

        viewModel.retry();

        assertEquals(2, requests.count("discover"));
        assertEquals(1, requests.lastPage);
        assertEquals(UiState.Status.LOADING, status());
    }

    @Test
    public void sportLoadFailureIsReported() {
        sports.callback.onError(AppError.of(AppError.Kind.SERVER));

        assertEquals(AppError.Kind.SERVER, viewModel.getSports().getValue().getError().getKind());
    }

    @Test
    public void clearingCancelsPendingCalls() {
        viewModel.refresh();

        viewModel.onCleared();

        assertEquals(1, requests.cancelled);
        assertEquals(1, sports.cancelled);
    }

    private UiState.Status status() {
        return viewModel.getResults().getValue().getStatus();
    }
}
