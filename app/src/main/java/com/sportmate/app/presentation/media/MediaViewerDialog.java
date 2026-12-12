package com.sportmate.app.presentation.media;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.DialogFragment;

import com.sportmate.app.R;
import com.sportmate.app.databinding.DialogMediaViewerBinding;
import com.sportmate.app.domain.model.CourtMedia;

import javax.inject.Inject;

import dagger.hilt.android.AndroidEntryPoint;

/** One photo full screen, with its caption and credit. */
@AndroidEntryPoint
public final class MediaViewerDialog extends DialogFragment {
    static final String TAG = "media_viewer";
    private static final String ARG_URL = "url";
    private static final String ARG_CAPTION = "caption";
    private static final String ARG_CREDIT = "credit";

    @Inject
    ImageLoader imageLoader;

    private DialogMediaViewerBinding binding;

    static MediaViewerDialog newInstance(CourtMedia media) {
        Bundle args = new Bundle();
        args.putString(ARG_URL, media.getPreviewUrl());
        args.putString(ARG_CAPTION, media.getCaption());
        args.putString(ARG_CREDIT, media.getCredit());
        MediaViewerDialog dialog = new MediaViewerDialog();
        dialog.setArguments(args);
        return dialog;
    }

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setStyle(STYLE_NO_TITLE, R.style.Theme_SportMate_MediaViewer);
    }

    @Nullable
    @Override
    public View onCreateView(
            @NonNull LayoutInflater inflater,
            @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState) {
        binding = DialogMediaViewerBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        Bundle args = requireArguments();
        binding.viewerClose.setOnClickListener(v -> dismiss());
        binding.getRoot().setOnClickListener(v -> dismiss());
        showText(binding.viewerCaption, args.getString(ARG_CAPTION));
        String credit = args.getString(ARG_CREDIT);
        showText(binding.viewerCredit, credit == null || credit.trim().isEmpty()
                ? null : getString(R.string.media_credit, credit));
        int width = getResources().getDisplayMetrics().widthPixels;
        imageLoader.load(binding.viewerImage, args.getString(ARG_URL), width, () -> {
            if (binding != null) {
                binding.viewerProgress.setVisibility(View.GONE);
            }
        });
    }

    private static void showText(TextView view, @Nullable String text) {
        boolean visible = text != null && !text.trim().isEmpty();
        view.setVisibility(visible ? View.VISIBLE : View.GONE);
        view.setText(visible ? text : null);
    }

    @Override
    public void onStart() {
        super.onStart();
        if (getDialog() != null && getDialog().getWindow() != null) {
            getDialog().getWindow().setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
        }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
