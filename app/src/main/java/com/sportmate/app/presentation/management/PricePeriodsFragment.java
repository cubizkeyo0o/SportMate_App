package com.sportmate.app.presentation.management;

import android.content.DialogInterface;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;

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
import com.sportmate.app.databinding.DialogPricePeriodBinding;
import com.sportmate.app.databinding.FragmentPricePeriodsBinding;
import com.sportmate.app.domain.common.AppError;
import com.sportmate.app.domain.model.ManagedPricePeriod;
import com.sportmate.app.domain.model.PricePeriod;
import com.sportmate.app.domain.model.Weekday;
import com.sportmate.app.presentation.common.ErrorMessages;
import com.sportmate.app.presentation.common.Event;
import com.sportmate.app.presentation.common.FormViews;
import com.sportmate.app.presentation.common.MoneyFormats;
import com.sportmate.app.presentation.common.UiState;
import com.sportmate.app.presentation.common.UiText;
import com.sportmate.app.presentation.courts.CourtFormats;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import dagger.hilt.android.AndroidEntryPoint;

/** Lists, adds, edits and deletes the price periods of one court unit. */
@AndroidEntryPoint
public final class PricePeriodsFragment extends Fragment implements PricePeriodsAdapter.Listener {
    private FragmentPricePeriodsBinding binding;
    private PricePeriodsViewModel viewModel;
    private PricePeriodsAdapter adapter;

    @Nullable
    @Override
    public View onCreateView(
            @NonNull LayoutInflater inflater,
            @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState) {
        binding = FragmentPricePeriodsBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        viewModel = new ViewModelProvider(this).get(PricePeriodsViewModel.class);
        Bundle args = requireArguments();
        String currency = args.getString(PricePeriodsViewModel.ARG_CURRENCY, "");
        String defaultPrice = args.getString(PricePeriodsViewModel.ARG_DEFAULT_PRICE);
        binding.toolbar.setSubtitle(args.getString(PricePeriodsViewModel.ARG_COURT_UNIT_NAME));
        binding.toolbar.setNavigationOnClickListener(v -> NavHostFragment.findNavController(this).navigateUp());
        binding.defaultPriceNote.setVisibility(defaultPrice == null ? View.GONE : View.VISIBLE);
        if (defaultPrice != null) {
            binding.defaultPriceNote.setText(getString(R.string.manage_price_periods_default,
                    MoneyFormats.amount(new BigDecimal(defaultPrice), currency, locale()), currency));
        }
        adapter = new PricePeriodsAdapter(this, currency, locale());
        binding.periodList.setAdapter(adapter);
        binding.retryButton.setOnClickListener(v -> viewModel.retry());
        binding.addButton.setOnClickListener(v -> showDialog(null));

        viewModel.getPeriods().observe(getViewLifecycleOwner(), this::render);
        viewModel.getBusy().observe(getViewLifecycleOwner(), busy -> {
            boolean idle = !Boolean.TRUE.equals(busy);
            binding.addButton.setEnabled(idle);
            adapter.setActionsEnabled(idle);
        });
        viewModel.getMessage().observe(getViewLifecycleOwner(), this::showMessage);
    }

    private void render(UiState<List<ManagedPricePeriod>> state) {
        UiState.Status status = state.getStatus();
        List<ManagedPricePeriod> periods = state.getData();
        boolean empty = status == UiState.Status.SUCCESS && (periods == null || periods.isEmpty());
        binding.progress.setVisibility(status == UiState.Status.LOADING ? View.VISIBLE : View.GONE);
        binding.errorGroup.setVisibility(status == UiState.Status.ERROR ? View.VISIBLE : View.GONE);
        binding.emptyMessage.setVisibility(empty ? View.VISIBLE : View.GONE);
        binding.periodList.setVisibility(status == UiState.Status.SUCCESS && !empty ? View.VISIBLE : View.GONE);
        binding.addButton.setVisibility(status == UiState.Status.SUCCESS ? View.VISIBLE : View.GONE);
        AppError error = state.getError();
        if (error != null) {
            binding.errorMessage.setText(ErrorMessages.resolve(requireContext(), error));
            binding.retryButton.setVisibility(error.getKind() == AppError.Kind.NOT_FOUND ? View.GONE : View.VISIBLE);
        }
        if (status == UiState.Status.SUCCESS) {
            adapter.submitList(periods);
        }
    }

    @Override
    public void onPeriodSelected(ManagedPricePeriod period) {
        showDialog(period);
    }

    /** Adds a period when {@code existing} is null, otherwise edits or deletes it. */
    private void showDialog(@Nullable ManagedPricePeriod existing) {
        DialogPricePeriodBinding dialogBinding = DialogPricePeriodBinding.inflate(getLayoutInflater());
        Weekday[] days = Weekday.values();
        List<String> dayNames = new ArrayList<>();
        for (Weekday day : days) {
            dayNames.add(getString(CourtFormats.dayLabel(day)));
        }
        dialogBinding.day.setAdapter(new ArrayAdapter<>(
                requireContext(), android.R.layout.simple_spinner_dropdown_item, dayNames));
        if (existing != null) {
            PricePeriod period = existing.getPeriod();
            dialogBinding.day.setSelection(period.getDay().ordinal());
            dialogBinding.startsInput.setText(period.getStartsAt());
            dialogBinding.endsInput.setText(period.getEndsAt());
            dialogBinding.priceInput.setText(period.getPricePerHour().toPlainString());
        } else {
            dialogBinding.day.setSelection(Weekday.MONDAY.ordinal());
        }

        MaterialAlertDialogBuilder builder = new MaterialAlertDialogBuilder(requireContext())
                .setTitle(existing == null ? R.string.manage_add_price_period_title : R.string.manage_edit_price_period_title)
                .setView(dialogBinding.getRoot())
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.action_save, null);
        if (existing != null) {
            builder.setNeutralButton(R.string.manage_action_delete, (d, which) -> confirmDelete(existing));
        }
        AlertDialog dialog = builder.create();
        dialog.setOnShowListener(d -> dialog.getButton(DialogInterface.BUTTON_POSITIVE).setOnClickListener(v -> {
            String startsAt = FormViews.text(dialogBinding.startsInput).trim();
            String endsAt = FormViews.text(dialogBinding.endsInput).trim();
            String price = FormViews.text(dialogBinding.priceInput).trim();
            Map<String, UiText> errors = CourtManagementInputRules.validatePricePeriod(startsAt, endsAt, price);
            FormViews.showFieldError(dialogBinding.startsLayout, errors.get(CourtManagementInputRules.FIELD_STARTS_AT));
            FormViews.showFieldError(dialogBinding.endsLayout, errors.get(CourtManagementInputRules.FIELD_ENDS_AT));
            FormViews.showFieldError(dialogBinding.priceLayout, errors.get(CourtManagementInputRules.FIELD_PRICE));
            int position = dialogBinding.day.getSelectedItemPosition();
            if (!errors.isEmpty() || position < 0) {
                return;
            }
            PricePeriod period = new PricePeriod(days[position], startsAt, endsAt, new BigDecimal(price));
            if (existing == null) {
                viewModel.add(period);
            } else {
                viewModel.update(existing.getId(), period);
            }
            dialog.dismiss();
        }));
        dialog.show();
    }

    private void confirmDelete(ManagedPricePeriod existing) {
        PricePeriod period = existing.getPeriod();
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.manage_delete_price_period_title)
                .setMessage(getString(R.string.manage_delete_price_period_message,
                        getString(CourtFormats.dayLabel(period.getDay())),
                        getString(R.string.court_hours_period, period.getStartsAt(), period.getEndsAt())))
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.manage_action_delete, (d, which) -> viewModel.delete(existing.getId()))
                .show();
    }

    private void showMessage(Event<UiText> event) {
        UiText text = event.getContentIfNotHandled();
        if (text != null) {
            Snackbar.make(binding.getRoot(), text.resolve(requireContext()), Snackbar.LENGTH_LONG).show();
        }
    }

    private Locale locale() {
        return ConfigurationCompat.getLocales(getResources().getConfiguration()).get(0);
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
        adapter = null;
    }
}
