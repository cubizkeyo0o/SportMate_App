package com.sportmate.app.presentation.management;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.NavController;
import androidx.navigation.fragment.NavHostFragment;

import com.sportmate.app.R;
import com.sportmate.app.databinding.FragmentCourtFormBinding;
import com.sportmate.app.domain.common.AppError;
import com.sportmate.app.domain.model.Court;
import com.sportmate.app.domain.model.CourtStatus;
import com.sportmate.app.domain.model.ManagedCourt;
import com.sportmate.app.presentation.common.ErrorMessages;
import com.sportmate.app.presentation.common.Event;
import com.sportmate.app.presentation.common.FormState;
import com.sportmate.app.presentation.common.FormViews;
import com.sportmate.app.presentation.common.UiState;
import com.sportmate.app.presentation.common.UiText;

import java.util.ArrayList;
import java.util.List;

import dagger.hilt.android.AndroidEntryPoint;

/**
 * Create a court (Admin) or edit one's details and online-booking status (Admin or its CourtOwner).
 * Only an Admin sees the owner picker.
 */
@AndroidEntryPoint
public final class CourtFormFragment extends Fragment {
    private FragmentCourtFormBinding binding;
    private CourtFormViewModel viewModel;
    // When creating, the owner picker starts with a "Choose an owner" entry that is not an owner.
    private int ownerOffset;

    @Nullable
    @Override
    public View onCreateView(
            @NonNull LayoutInflater inflater,
            @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState) {
        binding = FragmentCourtFormBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        viewModel = new ViewModelProvider(this).get(CourtFormViewModel.class);
        binding.toolbar.setTitle(viewModel.isCreating() ? R.string.manage_create_court_title : R.string.manage_edit_court_title);
        binding.toolbar.setNavigationOnClickListener(v -> NavHostFragment.findNavController(this).navigateUp());
        binding.retryButton.setOnClickListener(v -> viewModel.retry());
        binding.activeSwitch.setVisibility(viewModel.isCreating() ? View.GONE : View.VISIBLE);
        if (viewModel.isCreating() && savedInstanceState == null) {
            binding.timeZoneInput.setText(CourtFormViewModel.DEFAULT_TIME_ZONE);
        }

        watch(binding.nameInput, CourtManagementInputRules.FIELD_NAME);
        watch(binding.descriptionInput, CourtManagementInputRules.FIELD_DESCRIPTION);
        watch(binding.addressInput, CourtManagementInputRules.FIELD_ADDRESS);
        watch(binding.cityInput, CourtManagementInputRules.FIELD_CITY);
        watch(binding.latitudeInput, CourtManagementInputRules.FIELD_LATITUDE);
        watch(binding.longitudeInput, CourtManagementInputRules.FIELD_LONGITUDE);
        watch(binding.timeZoneInput, CourtManagementInputRules.FIELD_TIME_ZONE);
        binding.saveButton.setOnClickListener(v -> save());

        viewModel.getData().observe(getViewLifecycleOwner(), this::renderData);
        viewModel.getForm().observe(getViewLifecycleOwner(), this::renderForm);
        viewModel.getFillForm().observe(getViewLifecycleOwner(), this::fillForm);
        viewModel.getSaved().observe(getViewLifecycleOwner(), this::onSaved);
    }

    private void watch(android.widget.EditText input, String field) {
        FormViews.onUserEdit(input, () -> viewModel.onFieldEdited(field));
    }

    private void save() {
        FormViews.hideKeyboard(binding.getRoot());
        int position = binding.owner.getSelectedItemPosition();
        int ownerOption = position < 0 ? -1 : position - ownerOffset;
        viewModel.save(
                FormViews.text(binding.nameInput),
                FormViews.text(binding.descriptionInput),
                FormViews.text(binding.addressInput),
                FormViews.text(binding.cityInput),
                FormViews.text(binding.latitudeInput),
                FormViews.text(binding.longitudeInput),
                FormViews.text(binding.timeZoneInput),
                binding.activeSwitch.isChecked(),
                ownerOption);
    }

    private void renderData(UiState<CourtFormViewModel.FormData> state) {
        UiState.Status status = state.getStatus();
        binding.progress.setVisibility(status == UiState.Status.LOADING ? View.VISIBLE : View.GONE);
        binding.errorGroup.setVisibility(status == UiState.Status.ERROR ? View.VISIBLE : View.GONE);
        binding.content.setVisibility(status == UiState.Status.SUCCESS ? View.VISIBLE : View.GONE);
        AppError error = state.getError();
        binding.errorMessage.setText(error == null ? null : ErrorMessages.resolve(requireContext(), error));

        CourtFormViewModel.FormData data = state.getData();
        if (data == null || !viewModel.canChooseOwner()) {
            binding.ownerGroup.setVisibility(View.GONE);
            return;
        }
        binding.ownerGroup.setVisibility(View.VISIBLE);
        List<String> labels = new ArrayList<>();
        ownerOffset = viewModel.isCreating() ? 1 : 0;
        if (viewModel.isCreating()) {
            labels.add(getString(R.string.manage_owner_choose));
        }
        for (CourtFormViewModel.OwnerOption option : data.ownerOptions) {
            labels.add(option.label.resolve(requireContext()));
        }
        int previous = binding.owner.getSelectedItemPosition();
        binding.owner.setAdapter(new ArrayAdapter<>(
                requireContext(), android.R.layout.simple_spinner_dropdown_item, labels));
        if (previous > 0 && previous < labels.size()) {
            binding.owner.setSelection(previous);
        } else if (data.selectedOwner >= 0) {
            binding.owner.setSelection(data.selectedOwner + ownerOffset);
        }
        boolean noOwners = data.ownerOptions.isEmpty();
        binding.ownerNote.setVisibility(noOwners ? View.VISIBLE : View.GONE);
        binding.saveButton.setEnabled(!(viewModel.isCreating() && noOwners));
    }

    private void renderForm(FormState state) {
        boolean saving = state.isLoading();
        binding.saveProgress.setVisibility(saving ? View.VISIBLE : View.GONE);
        binding.saveButton.setEnabled(!saving && !creatingWithoutOwners());
        binding.owner.setEnabled(!saving);
        binding.activeSwitch.setEnabled(!saving);
        FormViews.showFieldError(binding.nameLayout, state.getFieldError(CourtManagementInputRules.FIELD_NAME));
        FormViews.showFieldError(binding.descriptionLayout, state.getFieldError(CourtManagementInputRules.FIELD_DESCRIPTION));
        FormViews.showFieldError(binding.addressLayout, state.getFieldError(CourtManagementInputRules.FIELD_ADDRESS));
        FormViews.showFieldError(binding.cityLayout, state.getFieldError(CourtManagementInputRules.FIELD_CITY));
        FormViews.showFieldError(binding.latitudeLayout, state.getFieldError(CourtManagementInputRules.FIELD_LATITUDE));
        FormViews.showFieldError(binding.longitudeLayout, state.getFieldError(CourtManagementInputRules.FIELD_LONGITUDE));
        FormViews.showFieldError(binding.timeZoneLayout, state.getFieldError(CourtManagementInputRules.FIELD_TIME_ZONE));
        UiText ownerError = state.getFieldError(CourtManagementInputRules.FIELD_OWNER);
        binding.ownerError.setVisibility(ownerError == null ? View.GONE : View.VISIBLE);
        binding.ownerError.setText(ownerError == null ? null : ownerError.resolve(requireContext()));
        FormViews.showGeneralError(binding.saveError, state.getError());
    }

    private boolean creatingWithoutOwners() {
        UiState<CourtFormViewModel.FormData> state = viewModel.getData().getValue();
        CourtFormViewModel.FormData data = state == null ? null : state.getData();
        return viewModel.isCreating() && viewModel.canChooseOwner() && data != null && data.ownerOptions.isEmpty();
    }

    // Only once after loading: text the user is typing survives configuration changes on its own.
    private void fillForm(Event<ManagedCourt> event) {
        ManagedCourt managed = event.getContentIfNotHandled();
        if (managed == null) {
            return;
        }
        Court court = managed.getCourt();
        binding.nameInput.setText(court.getName());
        binding.descriptionInput.setText(court.getDescription());
        binding.addressInput.setText(court.getAddress());
        binding.cityInput.setText(court.getCity());
        binding.latitudeInput.setText(court.getLatitude().toPlainString());
        binding.longitudeInput.setText(court.getLongitude().toPlainString());
        binding.timeZoneInput.setText(court.getTimeZoneId());
        binding.activeSwitch.setChecked(court.getStatus() == CourtStatus.ACTIVE);
    }

    private void onSaved(Event<ManagedCourt> event) {
        ManagedCourt court = event.getContentIfNotHandled();
        if (court == null) {
            return;
        }
        NavController navController = NavHostFragment.findNavController(this);
        if (viewModel.isCreating()) {
            Toast.makeText(requireContext(), R.string.manage_court_created, Toast.LENGTH_SHORT).show();
            // The form is removed, so Back from the new court returns to the list.
            Bundle args = new Bundle();
            args.putString(ManageCourtViewModel.ARG_COURT_ID, court.getId());
            navController.navigate(R.id.action_court_form_to_manage_court, args);
        } else {
            Toast.makeText(requireContext(), R.string.manage_court_saved, Toast.LENGTH_SHORT).show();
            navController.navigateUp();
        }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
