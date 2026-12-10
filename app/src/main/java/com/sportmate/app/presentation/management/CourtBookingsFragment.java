package com.sportmate.app.presentation.management;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.os.ConfigurationCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.fragment.NavHostFragment;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.snackbar.Snackbar;
import com.sportmate.app.R;
import com.sportmate.app.databinding.FragmentCourtBookingsBinding;
import com.sportmate.app.domain.common.AppError;
import com.sportmate.app.domain.model.Booking;
import com.sportmate.app.presentation.booking.BookingFormats;
import com.sportmate.app.presentation.common.ErrorMessages;
import com.sportmate.app.presentation.common.Event;
import com.sportmate.app.presentation.common.UiState;
import com.sportmate.app.presentation.common.UiText;

import java.text.DateFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import dagger.hilt.android.AndroidEntryPoint;

/** The bookings of one managed court; tapping a booking offers cancel, completed or no-show. */
@AndroidEntryPoint
public final class CourtBookingsFragment extends Fragment implements CourtBookingsAdapter.Listener {
    private FragmentCourtBookingsBinding binding;
    private CourtBookingsViewModel viewModel;
    private CourtBookingsAdapter adapter;
    private Locale locale;

    @Nullable
    @Override
    public View onCreateView(
            @NonNull LayoutInflater inflater,
            @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState) {
        binding = FragmentCourtBookingsBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        viewModel = new ViewModelProvider(this).get(CourtBookingsViewModel.class);
        locale = ConfigurationCompat.getLocales(getResources().getConfiguration()).get(0);
        String courtName = getArguments() == null ? null : getArguments().getString(CourtBookingsViewModel.ARG_COURT_NAME);
        if (courtName != null) {
            binding.toolbar.setSubtitle(courtName);
        }
        binding.toolbar.setNavigationOnClickListener(v -> NavHostFragment.findNavController(this).navigateUp());
        adapter = new CourtBookingsAdapter(this, locale);
        binding.bookingList.setAdapter(adapter);
        binding.retryButton.setOnClickListener(v -> viewModel.retry());

        viewModel.getBookings().observe(getViewLifecycleOwner(), this::render);
        viewModel.getBusy().observe(getViewLifecycleOwner(), busy -> {
            boolean isBusy = Boolean.TRUE.equals(busy);
            binding.actionProgress.setVisibility(isBusy ? View.VISIBLE : View.GONE);
            adapter.setActionsEnabled(!isBusy);
        });
        viewModel.getMessage().observe(getViewLifecycleOwner(), this::showMessage);
    }

    @Override
    public void onResume() {
        super.onResume();
        viewModel.refresh();
    }

    private void render(UiState<List<Booking>> state) {
        UiState.Status status = state.getStatus();
        List<Booking> bookings = state.getData();
        boolean empty = status == UiState.Status.SUCCESS && (bookings == null || bookings.isEmpty());

        binding.progress.setVisibility(status == UiState.Status.LOADING ? View.VISIBLE : View.GONE);
        binding.errorGroup.setVisibility(status == UiState.Status.ERROR ? View.VISIBLE : View.GONE);
        binding.emptyMessage.setVisibility(empty ? View.VISIBLE : View.GONE);
        binding.bookingList.setVisibility(status == UiState.Status.SUCCESS && !empty ? View.VISIBLE : View.GONE);

        AppError error = state.getError();
        binding.errorMessage.setText(error == null ? null : ErrorMessages.resolve(requireContext(), error));
        if (status == UiState.Status.SUCCESS) {
            adapter.submitList(bookings);
        }
    }

    @Override
    public void onBookingSelected(Booking booking) {
        List<CourtBookingsViewModel.Action> actions = new ArrayList<>();
        List<CharSequence> labels = new ArrayList<>();
        if (CourtBookingsViewModel.canFinish(booking)) {
            actions.add(CourtBookingsViewModel.Action.COMPLETE);
            labels.add(getString(R.string.manage_booking_action_complete));
            actions.add(CourtBookingsViewModel.Action.NO_SHOW);
            labels.add(getString(R.string.manage_booking_action_no_show));
        }
        if (CourtBookingsViewModel.canCancel(booking)) {
            actions.add(CourtBookingsViewModel.Action.CANCEL);
            labels.add(getString(R.string.manage_booking_action_cancel));
        }

        String title = getString(R.string.manage_booking_actions_title,
                BookingFormats.date(booking.getLocalDate(), DateFormat.MEDIUM, locale),
                getString(R.string.court_hours_period, booking.getLocalStartTime(), booking.getLocalEndTime()));
        MaterialAlertDialogBuilder builder = new MaterialAlertDialogBuilder(requireContext())
                .setTitle(title)
                .setNegativeButton(android.R.string.cancel, null);
        if (actions.isEmpty()) {
            builder.setMessage(R.string.manage_booking_no_actions);
        } else {
            builder.setItems(labels.toArray(new CharSequence[0]),
                    (dialog, which) -> viewModel.perform(booking, actions.get(which)));
        }
        builder.show();
    }

    private void showMessage(Event<UiText> event) {
        UiText text = event.getContentIfNotHandled();
        if (text != null) {
            Snackbar.make(binding.getRoot(), text.resolve(requireContext()), Snackbar.LENGTH_LONG).show();
        }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
        adapter = null;
    }
}
