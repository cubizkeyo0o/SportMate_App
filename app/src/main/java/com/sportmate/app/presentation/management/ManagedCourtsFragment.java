package com.sportmate.app.presentation.management;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.fragment.NavHostFragment;

import com.sportmate.app.R;
import com.sportmate.app.databinding.FragmentManagedCourtsBinding;
import com.sportmate.app.domain.common.AppError;
import com.sportmate.app.domain.model.ManagedCourt;
import com.sportmate.app.presentation.common.ErrorMessages;
import com.sportmate.app.presentation.common.UiState;

import java.util.List;

import dagger.hilt.android.AndroidEntryPoint;

/** Courts the signed-in Admin or CourtOwner manages; Admin can create a court from here. */
@AndroidEntryPoint
public final class ManagedCourtsFragment extends Fragment implements ManagedCourtsAdapter.Listener {
    private FragmentManagedCourtsBinding binding;
    private ManagedCourtsViewModel viewModel;
    private ManagedCourtsAdapter adapter;

    @Nullable
    @Override
    public View onCreateView(
            @NonNull LayoutInflater inflater,
            @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState) {
        binding = FragmentManagedCourtsBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        viewModel = new ViewModelProvider(this).get(ManagedCourtsViewModel.class);
        binding.toolbar.setNavigationOnClickListener(v -> NavHostFragment.findNavController(this).navigateUp());
        adapter = new ManagedCourtsAdapter(this);
        binding.courtList.setAdapter(adapter);
        binding.retryButton.setOnClickListener(v -> viewModel.retry());
        binding.createCourtButton.setVisibility(viewModel.canCreateCourts() ? View.VISIBLE : View.GONE);
        binding.createCourtButton.setOnClickListener(v ->
                NavHostFragment.findNavController(this).navigate(R.id.action_managed_courts_to_court_form));
        viewModel.getCourts().observe(getViewLifecycleOwner(), this::render);
    }

    @Override
    public void onResume() {
        super.onResume();
        viewModel.refresh();
    }

    private void render(UiState<List<ManagedCourt>> state) {
        UiState.Status status = state.getStatus();
        List<ManagedCourt> courts = state.getData();
        boolean empty = status == UiState.Status.SUCCESS && (courts == null || courts.isEmpty());

        binding.progress.setVisibility(status == UiState.Status.LOADING ? View.VISIBLE : View.GONE);
        binding.errorGroup.setVisibility(status == UiState.Status.ERROR ? View.VISIBLE : View.GONE);
        binding.emptyMessage.setVisibility(empty ? View.VISIBLE : View.GONE);
        binding.courtList.setVisibility(status == UiState.Status.SUCCESS && !empty ? View.VISIBLE : View.GONE);

        AppError error = state.getError();
        binding.errorMessage.setText(error == null ? null : ErrorMessages.resolve(requireContext(), error));
        if (status == UiState.Status.SUCCESS) {
            adapter.submitList(courts);
        }
    }

    @Override
    public void onCourtSelected(ManagedCourt court) {
        Bundle args = new Bundle();
        args.putString(ManageCourtViewModel.ARG_COURT_ID, court.getId());
        NavHostFragment.findNavController(this).navigate(R.id.action_managed_courts_to_manage_court, args);
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
        adapter = null;
    }
}
