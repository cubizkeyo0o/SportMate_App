package com.sportmate.app.presentation.management;

import android.content.DialogInterface;
import android.net.Uri;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.PickVisualMediaRequest;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.fragment.NavHostFragment;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.snackbar.Snackbar;
import com.sportmate.app.R;
import com.sportmate.app.databinding.DialogAddMediaBinding;
import com.sportmate.app.databinding.FragmentCourtMediaBinding;
import com.sportmate.app.domain.common.AppError;
import com.sportmate.app.domain.model.CourtMedia;
import com.sportmate.app.domain.model.ManagedCourtUnit;
import com.sportmate.app.presentation.common.ErrorMessages;
import com.sportmate.app.presentation.common.Event;
import com.sportmate.app.presentation.common.FormViews;
import com.sportmate.app.presentation.common.UiState;
import com.sportmate.app.presentation.common.UiText;
import com.sportmate.app.presentation.media.ImageLoader;
import com.sportmate.app.presentation.media.MediaActions;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import javax.inject.Inject;

import dagger.hilt.android.AndroidEntryPoint;

/**
 * Photos and YouTube videos of a managed venue and of its courts: add a photo from the device, add a
 * video link, show an item first (the venue's first photo is its cover) or delete it.
 */
@AndroidEntryPoint
public final class CourtMediaFragment extends Fragment implements ManagedMediaAdapter.Listener {
    @Inject
    ImageLoader imageLoader;

    private FragmentCourtMediaBinding binding;
    private CourtMediaViewModel viewModel;
    private ManagedMediaAdapter adapter;
    private ActivityResultLauncher<PickVisualMediaRequest> pickPhoto;

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        pickPhoto = registerForActivityResult(new ActivityResultContracts.PickVisualMedia(), this::onPhotoPicked);
    }

    @Nullable
    @Override
    public View onCreateView(
            @NonNull LayoutInflater inflater,
            @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState) {
        binding = FragmentCourtMediaBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        viewModel = new ViewModelProvider(this).get(CourtMediaViewModel.class);
        binding.toolbar.setNavigationOnClickListener(v -> NavHostFragment.findNavController(this).navigateUp());
        String courtName = getArguments() == null ? null : getArguments().getString(CourtMediaViewModel.ARG_COURT_NAME);
        binding.toolbar.setSubtitle(courtName);

        adapter = new ManagedMediaAdapter(imageLoader, this);
        binding.mediaList.setAdapter(adapter);
        binding.retryButton.setOnClickListener(v -> viewModel.retry());
        binding.addPhotoButton.setOnClickListener(v -> pickPhoto.launch(new PickVisualMediaRequest.Builder()
                .setMediaType(ActivityResultContracts.PickVisualMedia.ImageOnly.INSTANCE)
                .build()));
        binding.addVideoButton.setOnClickListener(v -> showAddDialog(null));

        viewModel.getMedia().observe(getViewLifecycleOwner(), this::renderMedia);
        viewModel.getCourtUnits().observe(getViewLifecycleOwner(), units -> adapter.setCourtNames(namesOf(units)));
        viewModel.getBusy().observe(getViewLifecycleOwner(), busy -> {
            boolean isBusy = Boolean.TRUE.equals(busy);
            binding.busyProgress.setVisibility(isBusy ? View.VISIBLE : View.GONE);
            binding.addPhotoButton.setEnabled(!isBusy);
            binding.addVideoButton.setEnabled(!isBusy);
            adapter.setEnabled(!isBusy);
        });
        viewModel.getMessage().observe(getViewLifecycleOwner(), this::showMessage);
    }

    private void renderMedia(UiState<List<CourtMedia>> state) {
        UiState.Status status = state.getStatus();
        List<CourtMedia> media = state.getData();
        boolean empty = status == UiState.Status.SUCCESS && (media == null || media.isEmpty());
        binding.progress.setVisibility(status == UiState.Status.LOADING ? View.VISIBLE : View.GONE);
        binding.errorGroup.setVisibility(status == UiState.Status.ERROR ? View.VISIBLE : View.GONE);
        binding.empty.setVisibility(empty ? View.VISIBLE : View.GONE);
        binding.mediaList.setVisibility(status == UiState.Status.SUCCESS && !empty ? View.VISIBLE : View.GONE);
        AppError error = state.getError();
        binding.errorMessage.setText(error == null ? null : ErrorMessages.resolve(requireContext(), error));
        adapter.submitList(status == UiState.Status.SUCCESS && media != null ? media : Collections.emptyList());
    }

    private void onPhotoPicked(@Nullable Uri uri) {
        if (uri == null || binding == null) {
            return;
        }
        ContentPhotoSource photo = new ContentPhotoSource(requireContext().getContentResolver(), uri);
        if (photo.size() > CourtMediaViewModel.MAX_PHOTO_BYTES) {
            viewModel.rejectTooLargePhoto();
            return;
        }
        showAddDialog(photo);
    }

    /** Asks where the photo or video goes and for a caption; a null photo means a video link. */
    private void showAddDialog(@Nullable ContentPhotoSource photo) {
        DialogAddMediaBinding dialogBinding = DialogAddMediaBinding.inflate(getLayoutInflater());
        List<ManagedCourtUnit> units = viewModel.getCourtUnits().getValue();
        List<ManagedCourtUnit> targets = units == null ? Collections.emptyList() : units;
        List<String> labels = new ArrayList<>();
        labels.add(getString(R.string.media_target_venue));
        for (ManagedCourtUnit unit : targets) {
            labels.add(unit.getName());
        }
        dialogBinding.target.setAdapter(new ArrayAdapter<>(
                requireContext(), android.R.layout.simple_spinner_dropdown_item, labels));
        dialogBinding.urlLayout.setVisibility(photo == null ? View.VISIBLE : View.GONE);

        AlertDialog dialog = new MaterialAlertDialogBuilder(requireContext())
                .setTitle(photo == null ? R.string.media_add_video_title : R.string.media_add_photo_title)
                .setView(dialogBinding.getRoot())
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(photo == null ? R.string.action_save : R.string.media_action_upload, null)
                .create();
        dialog.setOnShowListener(d -> dialog.getButton(DialogInterface.BUTTON_POSITIVE).setOnClickListener(v -> {
            int position = dialogBinding.target.getSelectedItemPosition();
            String courtUnitId = position <= 0 || position > targets.size() ? null : targets.get(position - 1).getId();
            String caption = FormViews.text(dialogBinding.captionInput);
            if (photo == null) {
                String url = FormViews.text(dialogBinding.urlInput).trim();
                if (url.isEmpty()) {
                    dialogBinding.urlLayout.setError(getString(R.string.media_video_link_required));
                    return;
                }
                viewModel.addVideo(courtUnitId, url, caption);
            } else {
                viewModel.uploadPhoto(courtUnitId, caption, photo);
            }
            dialog.dismiss();
        }));
        dialog.show();
    }

    @Override
    public void onMediaOpen(CourtMedia media) {
        MediaActions.open(this, media);
    }

    @Override
    public void onMediaMoveFirst(CourtMedia media) {
        viewModel.moveFirst(media.getId());
    }

    @Override
    public void onMediaDelete(CourtMedia media) {
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.media_delete_title)
                .setMessage(R.string.media_delete_message)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.media_action_delete, (d, which) -> viewModel.delete(media.getId()))
                .show();
    }

    private static Map<String, String> namesOf(@Nullable List<ManagedCourtUnit> units) {
        Map<String, String> names = new LinkedHashMap<>();
        if (units != null) {
            for (ManagedCourtUnit unit : units) {
                names.put(unit.getId(), unit.getName());
            }
        }
        return names;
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
