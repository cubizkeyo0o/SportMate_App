package com.sportmate.app.presentation.media;

import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.fragment.app.Fragment;

import com.sportmate.app.R;
import com.sportmate.app.domain.model.CourtMedia;
import com.sportmate.app.domain.model.MediaKind;

/** Opens a photo full screen, or a video in the YouTube app or the browser. */
public final class MediaActions {
    private MediaActions() {
    }

    public static void open(@NonNull Fragment fragment, @NonNull CourtMedia media) {
        if (media.getKind() == MediaKind.VIDEO) {
            try {
                fragment.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(media.getUrl())));
            } catch (ActivityNotFoundException e) {
                Toast.makeText(fragment.requireContext(), R.string.media_video_cannot_open, Toast.LENGTH_SHORT).show();
            }
            return;
        }
        MediaViewerDialog.newInstance(media).show(fragment.getChildFragmentManager(), MediaViewerDialog.TAG);
    }

    /** What a screen reader says for a gallery item. */
    @NonNull
    static String describe(@NonNull Context context, @NonNull CourtMedia media) {
        String caption = media.getCaption();
        boolean hasCaption = caption != null && !caption.trim().isEmpty();
        int kind = media.getKind() == MediaKind.VIDEO ? R.string.media_kind_video : R.string.media_kind_photo;
        return hasCaption
                ? context.getString(R.string.media_description_with_caption, context.getString(kind), caption)
                : context.getString(kind);
    }
}
