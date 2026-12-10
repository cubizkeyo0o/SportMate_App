package com.sportmate.app.presentation.playrequest;

import android.app.DatePickerDialog;
import android.app.TimePickerDialog;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.EditText;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.fragment.NavHostFragment;

import com.sportmate.app.R;
import com.sportmate.app.databinding.FragmentCreatePlayRequestBinding;
import com.sportmate.app.domain.common.AppError;
import com.sportmate.app.domain.model.PlayRequest;
import com.sportmate.app.domain.model.SkillLevel;
import com.sportmate.app.domain.model.Sport;
import com.sportmate.app.presentation.common.ErrorMessages;
import com.sportmate.app.presentation.common.UiState;
import com.sportmate.app.presentation.common.UiText;

import java.text.DateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;

import dagger.hilt.android.AndroidEntryPoint;

/** Edits the host's request with the create form. The rules live in EditPlayRequestViewModel. */
@AndroidEntryPoint
public final class EditPlayRequestFragment extends Fragment {
    private FragmentCreatePlayRequestBinding binding;
    private EditPlayRequestViewModel viewModel;
    private final List<Sport> sports = new ArrayList<>();
    private Calendar startsAt;
    private Calendar endsAt;
    private boolean textFilled;

    @Nullable
    @Override
    public View onCreateView(
            @NonNull LayoutInflater inflater,
            @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState) {
        binding = FragmentCreatePlayRequestBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        viewModel = new ViewModelProvider(this).get(EditPlayRequestViewModel.class);
        binding.toolbar.setTitle(R.string.play_edit_title);
        binding.toolbar.setNavigationOnClickListener(v -> NavHostFragment.findNavController(this).navigateUp());
        binding.createButton.setText(R.string.play_edit_save);
        binding.profileNote.setText(R.string.play_edit_profile_note);
        binding.retryButton.setOnClickListener(v -> viewModel.retry());
        configureSkillOptions();
        binding.startButton.setOnClickListener(v -> chooseDateTime(true));
        binding.endButton.setOnClickListener(v -> chooseDateTime(false));
        binding.createButton.setOnClickListener(v -> viewModel.save(readInput()));
        textFilled = false;
        viewModel.getOptions().observe(getViewLifecycleOwner(), this::renderOptions);
        viewModel.getError().observe(getViewLifecycleOwner(), this::renderError);
        viewModel.getSaving().observe(getViewLifecycleOwner(), saving -> updateSaveButton());
        viewModel.getSaved().observe(getViewLifecycleOwner(), event -> {
            if (event.getContentIfNotHandled() != null) {
                // The detail screen reloads the request when it is shown again.
                NavHostFragment.findNavController(this).popBackStack();
            }
        });
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }

    private void configureSkillOptions() {
        List<String> minimum = new ArrayList<>();
        minimum.add(getString(R.string.play_choose_any_skill));
        List<String> maximum = new ArrayList<>();
        maximum.add(getString(R.string.play_choose_any_max_skill));
        for (SkillLevel level : SkillLevel.values()) {
            String label = PlayRequestFormats.skillLabel(requireContext(), level, getString(R.string.play_skill_any));
            minimum.add(label);
            maximum.add(label);
        }
        binding.minSkill.setAdapter(new ArrayAdapter<>(
                requireContext(), android.R.layout.simple_spinner_dropdown_item, minimum));
        binding.maxSkill.setAdapter(new ArrayAdapter<>(
                requireContext(), android.R.layout.simple_spinner_dropdown_item, maximum));
    }

    private void renderOptions(UiState<EditPlayRequestViewModel.Options> state) {
        UiState.Status status = state.getStatus();
        binding.progress.setVisibility(status == UiState.Status.LOADING ? View.VISIBLE : View.GONE);
        binding.errorGroup.setVisibility(status == UiState.Status.ERROR ? View.VISIBLE : View.GONE);
        binding.content.setVisibility(status == UiState.Status.SUCCESS ? View.VISIBLE : View.GONE);
        AppError error = state.getError();
        binding.errorMessage.setText(error == null ? null : ErrorMessages.resolve(requireContext(), error));
        EditPlayRequestViewModel.Options options = state.getData();
        if (status != UiState.Status.SUCCESS || options == null) {
            return;
        }

        PlayRequest request = options.request;
        sports.clear();
        sports.addAll(options.sports);
        List<String> labels = new ArrayList<>();
        for (Sport sport : sports) {
            labels.add(sport.getName());
        }
        binding.sport.setAdapter(new ArrayAdapter<>(
                requireContext(), android.R.layout.simple_spinner_dropdown_item, labels));
        // The request's own sport is listed first.
        binding.sport.setSelection(0);

        // The matching details always show the backend's values: after a reload caused by someone
        // asking to join, values typed into fields that are now locked would not be saved.
        binding.titleInput.setText(request.getTitle());
        binding.spotsInput.setText(String.valueOf(request.getSpotsNeeded()));
        binding.latitudeInput.setText(EditPlayRequestViewModel.coordinateText(request.getLatitude()));
        binding.longitudeInput.setText(EditPlayRequestViewModel.coordinateText(request.getLongitude()));
        binding.minSkill.setSelection(skillPosition(request.getMinSkillLevel()));
        binding.maxSkill.setSelection(skillPosition(request.getMaxSkillLevel()));
        startsAt = calendar(request.getStartsAtUtcMillis());
        endsAt = calendar(request.getEndsAtUtcMillis());
        binding.startButton.setText(formatSelection(startsAt));
        binding.endButton.setText(formatSelection(endsAt));
        if (!textFilled) {
            // Description and location name stay editable, so they keep what the user typed.
            binding.descriptionInput.setText(request.getDescription());
            binding.locationNameInput.setText(request.getLocationName());
            textFilled = true;
        }

        boolean editable = EditPlayRequestViewModel.canEdit(request);
        boolean matchingEditable = editable && !options.matchingLocked;
        binding.profileNote.setVisibility(matchingEditable ? View.VISIBLE : View.GONE);
        binding.lockedNote.setVisibility(editable && options.matchingLocked ? View.VISIBLE : View.GONE);
        setEnabled(matchingEditable, binding.titleInput, binding.spotsInput, binding.latitudeInput,
                binding.longitudeInput);
        binding.sport.setEnabled(matchingEditable && sports.size() > 1);
        binding.minSkill.setEnabled(matchingEditable);
        binding.maxSkill.setEnabled(matchingEditable);
        binding.startButton.setEnabled(matchingEditable);
        binding.endButton.setEnabled(matchingEditable);
        setEnabled(editable, binding.descriptionInput, binding.locationNameInput);
        updateSaveButton();
    }

    private void renderError(@Nullable UiText error) {
        binding.formError.setVisibility(error == null ? View.GONE : View.VISIBLE);
        binding.formError.setText(error == null ? null : error.resolve(requireContext()));
    }

    private void updateSaveButton() {
        UiState<EditPlayRequestViewModel.Options> state = viewModel.getOptions().getValue();
        boolean loaded = state != null && state.getStatus() == UiState.Status.SUCCESS && state.getData() != null;
        binding.createButton.setEnabled(loaded
                && EditPlayRequestViewModel.canEdit(state.getData().request)
                && !Boolean.TRUE.equals(viewModel.getSaving().getValue()));
    }

    private EditPlayRequestViewModel.Input readInput() {
        EditPlayRequestViewModel.Input input = new EditPlayRequestViewModel.Input();
        int sportPosition = binding.sport.getSelectedItemPosition();
        input.sportId = sportPosition >= 0 && sportPosition < sports.size() ? sports.get(sportPosition).getId() : null;
        input.title = text(binding.titleInput);
        input.description = text(binding.descriptionInput);
        input.startsAtUtcMillis = startsAt.getTimeInMillis();
        input.endsAtUtcMillis = endsAt.getTimeInMillis();
        input.spots = text(binding.spotsInput);
        input.latitude = text(binding.latitudeInput);
        input.longitude = text(binding.longitudeInput);
        input.minSkillLevel = selectedSkill(binding.minSkill.getSelectedItemPosition());
        input.maxSkillLevel = selectedSkill(binding.maxSkill.getSelectedItemPosition());
        input.locationName = text(binding.locationNameInput);
        return input;
    }

    private void chooseDateTime(boolean chooseStart) {
        Calendar selected = chooseStart ? startsAt : endsAt;
        new DatePickerDialog(
                requireContext(),
                (datePicker, year, month, day) -> new TimePickerDialog(
                        requireContext(),
                        (timePicker, hour, minute) -> {
                            Calendar result = (Calendar) selected.clone();
                            result.set(year, month, day, hour, minute, 0);
                            result.set(Calendar.MILLISECOND, 0);
                            if (chooseStart) {
                                startsAt = result;
                                binding.startButton.setText(formatSelection(startsAt));
                            } else {
                                endsAt = result;
                                binding.endButton.setText(formatSelection(endsAt));
                            }
                        },
                        selected.get(Calendar.HOUR_OF_DAY),
                        selected.get(Calendar.MINUTE),
                        true).show(),
                selected.get(Calendar.YEAR),
                selected.get(Calendar.MONTH),
                selected.get(Calendar.DAY_OF_MONTH)).show();
    }

    private static Calendar calendar(long utcMillis) {
        Calendar calendar = Calendar.getInstance();
        calendar.setTimeInMillis(utcMillis);
        return calendar;
    }

    private static int skillPosition(@Nullable SkillLevel level) {
        return level == null ? 0 : level.ordinal() + 1;
    }

    @Nullable
    private static SkillLevel selectedSkill(int position) {
        return position <= 0 ? null : SkillLevel.values()[position - 1];
    }

    private static void setEnabled(boolean enabled, EditText... inputs) {
        for (EditText input : inputs) {
            input.setEnabled(enabled);
        }
    }

    private static String formatSelection(Calendar calendar) {
        return DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(calendar.getTime());
    }

    private static String text(EditText input) {
        return input.getText() == null ? "" : input.getText().toString();
    }
}
