package com.sportmate.app.presentation.management;

import android.content.DialogInterface;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.core.os.ConfigurationCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.fragment.NavHostFragment;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.snackbar.Snackbar;
import com.sportmate.app.R;
import com.sportmate.app.databinding.DialogCourtUnitBinding;
import com.sportmate.app.databinding.DialogOperatingHourBinding;
import com.sportmate.app.databinding.FragmentManageCourtBinding;
import com.sportmate.app.domain.common.AppError;
import com.sportmate.app.domain.model.Court;
import com.sportmate.app.domain.model.ManagedCourt;
import com.sportmate.app.domain.model.ManagedCourtUnit;
import com.sportmate.app.domain.model.ManagedOperatingHour;
import com.sportmate.app.domain.model.Sport;
import com.sportmate.app.domain.model.Weekday;
import com.sportmate.app.presentation.common.ErrorMessages;
import com.sportmate.app.presentation.common.Event;
import com.sportmate.app.presentation.common.FormViews;
import com.sportmate.app.presentation.common.UiState;
import com.sportmate.app.presentation.common.UiText;
import com.sportmate.app.presentation.courts.CourtFormats;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import dagger.hilt.android.AndroidEntryPoint;

/**
 * One managed venue: its details (edited on their own screen), its courts (court units: name,
 * sport and price), its weekly operating hours, and ways to its bookings and its photos and videos. Court units and periods
 * are added and edited in dialogs.
 */
@AndroidEntryPoint
public final class ManageCourtFragment extends Fragment
        implements ManagedCourtUnitsAdapter.Listener, ManagedHoursAdapter.Listener {
    /** New court units start with this currency; the manager can change it. */
    private static final String DEFAULT_CURRENCY = "VND";

    private FragmentManageCourtBinding binding;
    private ManageCourtViewModel viewModel;
    private ManagedCourtUnitsAdapter sportsAdapter;
    private ManagedHoursAdapter hoursAdapter;

    @Nullable
    @Override
    public View onCreateView(
            @NonNull LayoutInflater inflater,
            @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState) {
        binding = FragmentManageCourtBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        viewModel = new ViewModelProvider(this).get(ManageCourtViewModel.class);
        Locale locale = ConfigurationCompat.getLocales(getResources().getConfiguration()).get(0);
        binding.toolbar.setNavigationOnClickListener(v -> NavHostFragment.findNavController(this).navigateUp());

        sportsAdapter = new ManagedCourtUnitsAdapter(this, locale);
        binding.sportList.setAdapter(sportsAdapter);
        hoursAdapter = new ManagedHoursAdapter(this);
        binding.hourList.setAdapter(hoursAdapter);

        binding.courtRetryButton.setOnClickListener(v -> viewModel.retryCourt());
        binding.sportsRetryButton.setOnClickListener(v -> viewModel.retryCourtUnits());
        binding.hoursRetryButton.setOnClickListener(v -> viewModel.retryHours());
        binding.editButton.setOnClickListener(v -> openEdit());
        binding.bookingsButton.setOnClickListener(v -> openBookings());
        binding.mediaButton.setOnClickListener(v -> openMedia());
        binding.addSportButton.setOnClickListener(v -> showAddSportDialog());
        binding.addHourButton.setOnClickListener(v -> showHourDialog(null));

        viewModel.getCourt().observe(getViewLifecycleOwner(), this::renderCourt);
        viewModel.getCourtUnits().observe(getViewLifecycleOwner(), this::renderSports);
        viewModel.getHours().observe(getViewLifecycleOwner(), this::renderHours);
        viewModel.getAddableSports().observe(getViewLifecycleOwner(), sports -> renderActions());
        viewModel.getBusy().observe(getViewLifecycleOwner(), busy -> renderActions());
        viewModel.getMessage().observe(getViewLifecycleOwner(), this::showMessage);
    }

    @Override
    public void onResume() {
        super.onResume();
        viewModel.refresh();
    }

    private void renderCourt(UiState<ManagedCourt> state) {
        UiState.Status status = state.getStatus();
        binding.courtProgress.setVisibility(status == UiState.Status.LOADING ? View.VISIBLE : View.GONE);
        binding.courtError.setVisibility(status == UiState.Status.ERROR ? View.VISIBLE : View.GONE);
        binding.courtRetryButton.setVisibility(status == UiState.Status.ERROR ? View.VISIBLE : View.GONE);
        binding.courtContent.setVisibility(status == UiState.Status.SUCCESS ? View.VISIBLE : View.GONE);
        AppError error = state.getError();
        binding.courtError.setText(error == null ? null : ErrorMessages.resolve(requireContext(), error));

        ManagedCourt managed = state.getData();
        if (managed == null) {
            return;
        }
        Court court = managed.getCourt();
        binding.toolbar.setTitle(court.getName());
        binding.courtName.setText(court.getName());
        binding.courtStatus.setText(CourtFormats.statusLabel(court.getStatus()));
        binding.addressValue.setText(court.getAddress());
        binding.cityValue.setText(court.getCity());
        binding.timeZoneValue.setText(court.getTimeZoneId());
    }

    private void renderSports(UiState<List<ManagedCourtUnit>> state) {
        List<ManagedCourtUnit> sports = state.getData();
        renderSection(state, sports == null || sports.isEmpty(), binding.sportsProgress, binding.sportsError,
                binding.sportsRetryButton, binding.sportsEmpty, binding.sportList);
        if (state.getStatus() == UiState.Status.SUCCESS) {
            sportsAdapter.submitList(sports);
        }
        renderActions();
    }

    private void renderHours(UiState<List<ManagedOperatingHour>> state) {
        List<ManagedOperatingHour> hours = state.getData();
        renderSection(state, hours == null || hours.isEmpty(), binding.hoursProgress, binding.hoursError,
                binding.hoursRetryButton, binding.hoursEmpty, binding.hourList);
        if (state.getStatus() == UiState.Status.SUCCESS) {
            hoursAdapter.submitList(hours);
        }
        renderActions();
    }

    private void renderSection(UiState<?> state, boolean emptyData, View progress, TextView error,
            View retry, View empty, View list) {
        UiState.Status status = state.getStatus();
        boolean isEmpty = status == UiState.Status.SUCCESS && emptyData;
        progress.setVisibility(status == UiState.Status.LOADING ? View.VISIBLE : View.GONE);
        error.setVisibility(status == UiState.Status.ERROR ? View.VISIBLE : View.GONE);
        retry.setVisibility(status == UiState.Status.ERROR ? View.VISIBLE : View.GONE);
        empty.setVisibility(isEmpty ? View.VISIBLE : View.GONE);
        list.setVisibility(status == UiState.Status.SUCCESS && !isEmpty ? View.VISIBLE : View.GONE);
        AppError appError = state.getError();
        error.setText(appError == null ? null : ErrorMessages.resolve(requireContext(), appError));
    }

    private void renderActions() {
        boolean busy = Boolean.TRUE.equals(viewModel.getBusy().getValue());
        binding.busyProgress.setVisibility(busy ? View.VISIBLE : View.GONE);
        sportsAdapter.setActionsEnabled(!busy);
        hoursAdapter.setActionsEnabled(!busy);

        List<Sport> addable = viewModel.getAddableSports().getValue();
        boolean sportsLoaded = isSuccess(viewModel.getCourtUnits().getValue());
        binding.addSportButton.setVisibility(sportsLoaded ? View.VISIBLE : View.GONE);
        binding.addSportButton.setEnabled(!busy && addable != null && !addable.isEmpty());

        boolean hoursLoaded = isSuccess(viewModel.getHours().getValue());
        binding.addHourButton.setVisibility(hoursLoaded ? View.VISIBLE : View.GONE);
        binding.addHourButton.setEnabled(!busy);
    }

    private void openEdit() {
        ManagedCourt court = currentCourt();
        if (court == null) {
            return;
        }
        Bundle args = new Bundle();
        args.putString(CourtFormViewModel.ARG_COURT_ID, court.getId());
        NavHostFragment.findNavController(this).navigate(R.id.action_manage_court_to_court_form, args);
    }

    private void openBookings() {
        ManagedCourt court = currentCourt();
        if (court == null) {
            return;
        }
        Bundle args = new Bundle();
        args.putString(CourtBookingsViewModel.ARG_COURT_ID, court.getId());
        args.putString(CourtBookingsViewModel.ARG_COURT_NAME, court.getCourt().getName());
        NavHostFragment.findNavController(this).navigate(R.id.action_manage_court_to_court_bookings, args);
    }

    private void openMedia() {
        ManagedCourt court = currentCourt();
        if (court == null) {
            return;
        }
        Bundle args = new Bundle();
        args.putString(CourtMediaViewModel.ARG_COURT_ID, court.getId());
        args.putString(CourtMediaViewModel.ARG_COURT_NAME, court.getCourt().getName());
        NavHostFragment.findNavController(this).navigate(R.id.action_manage_court_to_court_media, args);
    }

    // --- Court units ---

    @Override
    public void onPricePeriodsSelected(ManagedCourtUnit sport) {
        ManagedCourt court = currentCourt();
        if (court == null) {
            return;
        }
        Bundle args = new Bundle();
        args.putString(PricePeriodsViewModel.ARG_COURT_ID, court.getId());
        args.putString(PricePeriodsViewModel.ARG_COURT_UNIT_ID, sport.getId());
        args.putString(PricePeriodsViewModel.ARG_COURT_UNIT_NAME, sport.getName());
        args.putString(PricePeriodsViewModel.ARG_DEFAULT_PRICE, sport.getPricePerHour().toPlainString());
        args.putString(PricePeriodsViewModel.ARG_CURRENCY, sport.getCurrency());
        NavHostFragment.findNavController(this).navigate(R.id.action_manage_court_to_price_periods, args);
    }

    private void showAddSportDialog() {
        List<Sport> addable = viewModel.getAddableSports().getValue();
        if (addable == null || addable.isEmpty()) {
            return;
        }
        DialogCourtUnitBinding dialogBinding = DialogCourtUnitBinding.inflate(getLayoutInflater());
        List<String> names = new ArrayList<>();
        for (Sport sport : addable) {
            names.add(sport.getName());
        }
        dialogBinding.sport.setAdapter(new ArrayAdapter<>(
                requireContext(), android.R.layout.simple_spinner_dropdown_item, names));
        dialogBinding.currencyInput.setText(DEFAULT_CURRENCY);
        dialogBinding.activeSwitch.setVisibility(View.GONE);

        AlertDialog dialog = new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.manage_add_sport_title)
                .setView(dialogBinding.getRoot())
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.action_save, null)
                .create();
        onPositive(dialog, () -> {
            int position = dialogBinding.sport.getSelectedItemPosition();
            if (position < 0 || position >= addable.size() || !validSportInput(dialogBinding)) {
                return false;
            }
            viewModel.addCourtUnit(FormViews.text(dialogBinding.nameInput).trim(), addable.get(position).getId(),
                    new BigDecimal(FormViews.text(dialogBinding.priceInput).trim()),
                    CourtManagementInputRules.normalizeCurrency(FormViews.text(dialogBinding.currencyInput)));
            return true;
        });
        dialog.show();
    }

    @Override
    public void onSportSelected(ManagedCourtUnit sport) {
        DialogCourtUnitBinding dialogBinding = DialogCourtUnitBinding.inflate(getLayoutInflater());
        dialogBinding.sport.setVisibility(View.GONE);
        dialogBinding.nameInput.setText(sport.getName());
        dialogBinding.priceInput.setText(sport.getPricePerHour().toPlainString());
        dialogBinding.currencyInput.setText(sport.getCurrency());
        dialogBinding.activeSwitch.setChecked(sport.isActive());
        // A court unit of an inactive sport can still be renamed, repriced or closed, but not reopened.
        boolean cannotReactivate = !sport.isSportActive() && !sport.isActive();
        dialogBinding.activeSwitch.setEnabled(!cannotReactivate);
        dialogBinding.inactiveSportNote.setVisibility(cannotReactivate ? View.VISIBLE : View.GONE);

        AlertDialog dialog = new MaterialAlertDialogBuilder(requireContext())
                .setTitle(getString(R.string.manage_edit_sport_title, sport.getName()))
                .setView(dialogBinding.getRoot())
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.action_save, null)
                .create();
        onPositive(dialog, () -> {
            if (!validSportInput(dialogBinding)) {
                return false;
            }
            viewModel.updateCourtUnit(sport.getId(), FormViews.text(dialogBinding.nameInput).trim(),
                    new BigDecimal(FormViews.text(dialogBinding.priceInput).trim()),
                    CourtManagementInputRules.normalizeCurrency(FormViews.text(dialogBinding.currencyInput)),
                    dialogBinding.activeSwitch.isChecked());
            return true;
        });
        dialog.show();
    }

    private boolean validSportInput(DialogCourtUnitBinding dialogBinding) {
        UiText nameError = CourtManagementInputRules.courtUnitName(FormViews.text(dialogBinding.nameInput));
        UiText priceError = CourtManagementInputRules.price(FormViews.text(dialogBinding.priceInput));
        UiText currencyError = CourtManagementInputRules.currency(FormViews.text(dialogBinding.currencyInput));
        FormViews.showFieldError(dialogBinding.nameLayout, nameError);
        FormViews.showFieldError(dialogBinding.priceLayout, priceError);
        FormViews.showFieldError(dialogBinding.currencyLayout, currencyError);
        return nameError == null && priceError == null && currencyError == null;
    }

    // --- Operating hours ---

    @Override
    public void onHourSelected(ManagedOperatingHour hour) {
        showHourDialog(hour);
    }

    /** Adds a period when {@code hour} is null, otherwise edits or deletes it. */
    private void showHourDialog(@Nullable ManagedOperatingHour hour) {
        DialogOperatingHourBinding dialogBinding = DialogOperatingHourBinding.inflate(getLayoutInflater());
        Weekday[] days = Weekday.values();
        List<String> dayNames = new ArrayList<>();
        for (Weekday day : days) {
            dayNames.add(getString(CourtFormats.dayLabel(day)));
        }
        dialogBinding.day.setAdapter(new ArrayAdapter<>(
                requireContext(), android.R.layout.simple_spinner_dropdown_item, dayNames));
        if (hour != null) {
            dialogBinding.day.setSelection(hour.getDay().ordinal());
            dialogBinding.opensInput.setText(hour.getOpensAt());
            dialogBinding.closesInput.setText(hour.getClosesAt());
        } else {
            dialogBinding.day.setSelection(Weekday.MONDAY.ordinal());
        }

        MaterialAlertDialogBuilder builder = new MaterialAlertDialogBuilder(requireContext())
                .setTitle(hour == null ? R.string.manage_add_hour_title : R.string.manage_edit_hour_title)
                .setView(dialogBinding.getRoot())
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.action_save, null);
        if (hour != null) {
            builder.setNeutralButton(R.string.manage_action_delete, (d, which) -> confirmDeleteHour(hour));
        }
        AlertDialog dialog = builder.create();
        onPositive(dialog, () -> {
            String opensAt = FormViews.text(dialogBinding.opensInput).trim();
            String closesAt = FormViews.text(dialogBinding.closesInput).trim();
            Map<String, UiText> errors = CourtManagementInputRules.validatePeriod(opensAt, closesAt);
            FormViews.showFieldError(dialogBinding.opensLayout, errors.get(CourtManagementInputRules.FIELD_OPENS_AT));
            FormViews.showFieldError(dialogBinding.closesLayout, errors.get(CourtManagementInputRules.FIELD_CLOSES_AT));
            int position = dialogBinding.day.getSelectedItemPosition();
            if (!errors.isEmpty() || position < 0) {
                return false;
            }
            Weekday day = days[position];
            if (hour == null) {
                viewModel.addHour(day, opensAt, closesAt);
            } else {
                viewModel.updateHour(hour.getId(), day, opensAt, closesAt);
            }
            return true;
        });
        dialog.show();
    }

    private void confirmDeleteHour(ManagedOperatingHour hour) {
        String day = getString(CourtFormats.dayLabel(hour.getDay()));
        String period = getString(R.string.court_hours_period, hour.getOpensAt(), hour.getClosesAt());
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.manage_delete_hour_title)
                .setMessage(getString(R.string.manage_delete_hour_message, day, period))
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.manage_action_delete, (d, which) -> viewModel.deleteHour(hour.getId()))
                .show();
    }

    // --- Helpers ---

    /** The dialog stays open while {@code onSave} reports invalid input (it shows the errors itself). */
    private static void onPositive(AlertDialog dialog, SaveAction onSave) {
        dialog.setOnShowListener(d -> dialog.getButton(DialogInterface.BUTTON_POSITIVE).setOnClickListener(v -> {
            if (onSave.run()) {
                dialog.dismiss();
            }
        }));
    }

    private interface SaveAction {
        /** @return whether the input was valid and the change was started */
        boolean run();
    }

    @Nullable
    private ManagedCourt currentCourt() {
        UiState<ManagedCourt> state = viewModel.getCourt().getValue();
        return state == null ? null : state.getData();
    }

    private static boolean isSuccess(@Nullable UiState<?> state) {
        return state != null && state.getStatus() == UiState.Status.SUCCESS;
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
        sportsAdapter = null;
        hoursAdapter = null;
    }
}
