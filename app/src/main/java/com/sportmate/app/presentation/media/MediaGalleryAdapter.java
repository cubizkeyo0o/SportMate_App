package com.sportmate.app.presentation.media;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.sportmate.app.R;
import com.sportmate.app.databinding.ItemMediaBinding;
import com.sportmate.app.domain.model.CourtMedia;
import com.sportmate.app.domain.model.MediaKind;

import java.util.Objects;

/** A horizontal strip of photos and videos; a video shows its preview with a play mark. */
public final class MediaGalleryAdapter extends ListAdapter<CourtMedia, MediaGalleryAdapter.ViewHolder> {
    public interface Listener {
        void onMediaSelected(CourtMedia media);
    }

    private static final DiffUtil.ItemCallback<CourtMedia> DIFF = new DiffUtil.ItemCallback<CourtMedia>() {
        @Override
        public boolean areItemsTheSame(@NonNull CourtMedia oldItem, @NonNull CourtMedia newItem) {
            return oldItem.getId().equals(newItem.getId());
        }

        @Override
        public boolean areContentsTheSame(@NonNull CourtMedia oldItem, @NonNull CourtMedia newItem) {
            return Objects.equals(oldItem.getPreviewUrl(), newItem.getPreviewUrl())
                    && Objects.equals(oldItem.getCaption(), newItem.getCaption());
        }
    };

    private final ImageLoader imageLoader;
    private final Listener listener;
    private final int widthRes;
    private final int heightRes;
    private final boolean showCaptions;

    /** {@code widthRes} and {@code heightRes} are dimensions of each card. */
    public MediaGalleryAdapter(
            ImageLoader imageLoader, Listener listener, int widthRes, int heightRes, boolean showCaptions) {
        super(DIFF);
        this.imageLoader = imageLoader;
        this.listener = listener;
        this.widthRes = widthRes;
        this.heightRes = heightRes;
        this.showCaptions = showCaptions;
    }

    /** Full-size gallery cards with captions. */
    public static MediaGalleryAdapter large(ImageLoader imageLoader, Listener listener) {
        return new MediaGalleryAdapter(
                imageLoader, listener, R.dimen.media_gallery_width, R.dimen.media_gallery_height, true);
    }

    /** Small cards without captions, e.g. under a court's name. */
    public static MediaGalleryAdapter small(ImageLoader imageLoader, Listener listener) {
        return new MediaGalleryAdapter(
                imageLoader, listener, R.dimen.media_unit_width, R.dimen.media_unit_height, false);
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        ItemMediaBinding binding = ItemMediaBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false);
        int width = parent.getResources().getDimensionPixelSize(widthRes);
        int height = parent.getResources().getDimensionPixelSize(heightRes);
        ViewGroup.LayoutParams card = binding.mediaCard.getLayoutParams();
        card.width = width;
        card.height = height;
        binding.mediaCard.setLayoutParams(card);
        binding.mediaCaption.getLayoutParams().width = width;
        return new ViewHolder(binding, width);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        CourtMedia media = getItem(position);
        ItemMediaBinding binding = holder.binding;
        imageLoader.load(binding.mediaImage, media.getPreviewUrl(), holder.width);
        boolean video = media.getKind() == MediaKind.VIDEO;
        binding.mediaPlay.setVisibility(video ? View.VISIBLE : View.GONE);
        String caption = media.getCaption();
        boolean hasCaption = showCaptions && caption != null && !caption.trim().isEmpty();
        binding.mediaCaption.setVisibility(hasCaption ? View.VISIBLE : View.GONE);
        binding.mediaCaption.setText(hasCaption ? caption : null);
        binding.mediaCard.setContentDescription(MediaActions.describe(binding.getRoot().getContext(), media));
        binding.mediaCard.setOnClickListener(v -> listener.onMediaSelected(media));
    }

    static final class ViewHolder extends RecyclerView.ViewHolder {
        final ItemMediaBinding binding;
        final int width;

        ViewHolder(ItemMediaBinding binding, int width) {
            super(binding.getRoot());
            this.binding = binding;
            this.width = width;
        }
    }
}
