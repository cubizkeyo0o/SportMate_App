package com.sportmate.app.presentation.courts;

import android.content.res.ColorStateList;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.fragment.NavHostFragment;

import com.google.android.material.chip.Chip;
import com.sportmate.app.R;
import com.sportmate.app.databinding.FragmentCourtsBinding;
import com.sportmate.app.domain.common.AppError;
import com.sportmate.app.domain.model.Court;
import com.sportmate.app.domain.model.Sport;
import com.sportmate.app.presentation.booking.BookCourtViewModel;
import com.sportmate.app.presentation.common.ErrorMessages;
import com.sportmate.app.presentation.common.SportIcons;
import com.sportmate.app.presentation.common.UiState;
import com.sportmate.app.presentation.media.ImageLoader;

import java.util.List;

import javax.inject.Inject;

import dagger.hilt.android.AndroidEntryPoint;

/**
 * Browse active courts, optionally only those offering one sport. In booking mode (the Book court
 * entry) a tapped court opens its slot grid, starting with the filtered sport; otherwise its details.
 */
@AndroidEntryPoint
public final class CourtsFragment extends Fragment implements CourtsAdapter.Listener {
    /** Optional navigation argument; true for the Book court entry. */
    public static final String ARG_BOOKING_MODE = "bookingMode";

    @Inject
    ImageLoader imageLoader;

    private FragmentCourtsBinding binding;
    private CourtsAdapter adapter;
    private CourtsViewModel viewModel;

    @Nullable
    @Override
    public View onCreateView(
            @NonNull LayoutInflater inflater,
            @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState) {
        binding = FragmentCourtsBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        viewModel = new ViewModelProvider(this).get(CourtsViewModel.class);
        binding.toolbar.setNavigationOnClickListener(v -> NavHostFragment.findNavController(this).navigateUp());
        if (isBookingMode()) {
            binding.toolbar.setTitle(R.string.book_court_title);
            binding.toolbar.setSubtitle(R.string.courts_booking_subtitle);
        }
        adapter = new CourtsAdapter(this, imageLoader);
        binding.courtList.setAdapter(adapter);
        binding.retryButton.setOnClickListener(v -> viewModel.retry());
        binding.sportChips.setOnCheckedStateChangeListener((group, checkedIds) -> {
            if (checkedIds.isEmpty()) {
                return;
            }
            View chip = group.findViewById(checkedIds.get(0));
            if (chip != null) {
                viewModel.selectSport(chip.getTag() instanceof String ? (String) chip.getTag() : null);
            }
        });
        viewModel.getCourts().observe(getViewLifecycleOwner(), this::render);
        viewModel.getSports().observe(getViewLifecycleOwner(), this::renderSports);
    }

    private void renderSports(List<Sport> sports) {
        binding.sportFilter.setVisibility(sports.isEmpty() ? View.GONE : View.VISIBLE);
        binding.sportChips.removeAllViews();
        if (sports.isEmpty()) {
            return;
        }
        String filter = viewModel.getSportFilter().getValue();
        binding.sportChips.addView(chip(null, getString(R.string.courts_filter_all), 0, filter == null));
        for (Sport sport : sports) {
            binding.sportChips.addView(chip(sport.getId(), sport.getName(), SportIcons.forSlug(sport.getSlug()),
                    sport.getId().equals(filter)));
        }
    }

    private Chip chip(@Nullable String sportId, String label, int icon, boolean checked) {
        Chip chip = new Chip(requireContext());
        chip.setId(View.generateViewId());
        chip.setTag(sportId);
        chip.setText(label);
        chip.setCheckable(true);
        chip.setCheckedIconVisible(false);
        if (icon != 0) {
            chip.setChipIconResource(icon);
            chip.setChipIconTint(ColorStateList.valueOf(ContextCompat.getColor(requireContext(), R.color.sm_court)));
            chip.setChipIconVisible(true);
        }
        chip.setChecked(checked);
        return chip;
    }

    private void render(UiState<List<Court>> state) {
        UiState.Status status = state.getStatus();
        List<Court> courts = state.getData();
        boolean empty = status == UiState.Status.SUCCESS && (courts == null || courts.isEmpty());

        binding.progress.setVisibility(status == UiState.Status.LOADING ? View.VISIBLE : View.GONE);
        binding.errorGroup.setVisibility(status == UiState.Status.ERROR ? View.VISIBLE : View.GONE);
        binding.emptyMessage.setVisibility(empty ? View.VISIBLE : View.GONE);
        binding.emptyMessage.setText(viewModel.getSportFilter().getValue() == null
                ? R.string.courts_empty : R.string.courts_empty_for_sport);
        binding.courtList.setVisibility(status == UiState.Status.SUCCESS && !empty ? View.VISIBLE : View.GONE);

        AppError error = state.getError();
        binding.errorMessage.setText(error == null ? null : ErrorMessages.resolve(requireContext(), error));
        if (status == UiState.Status.SUCCESS) {
            adapter.submitList(courts);
        }
    }

    private boolean isBookingMode() {
        Bundle args = getArguments();
        return args != null && args.getBoolean(ARG_BOOKING_MODE, false);
    }

    @Override
    public void onCourtSelected(Court court) {
        if (isBookingMode()) {
            Bundle args = new Bundle();
            args.putString(BookCourtViewModel.ARG_COURT_ID, court.getId());
            args.putString(BookCourtViewModel.ARG_SPORT_ID, viewModel.getSportFilter().getValue());
            NavHostFragment.findNavController(this).navigate(R.id.action_courts_to_book_court, args);
            return;
        }
        Bundle args = new Bundle();
        args.putString(CourtDetailViewModel.ARG_COURT_ID, court.getId());
        NavHostFragment.findNavController(this).navigate(R.id.action_courts_to_court_detail, args);
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
        adapter = null;
    }
}
