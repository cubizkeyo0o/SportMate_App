package com.sportmate.app.presentation.management;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.sportmate.app.R;
import com.sportmate.app.databinding.ItemManagedMediaBinding;
import com.sportmate.app.domain.model.CourtMedia;
import com.sportmate.app.domain.model.MediaKind;
import com.sportmate.app.presentation.media.ImageLoader;

import java.util.Collections;
import java.util.Map;
import java.util.Objects;

/**
 * A venue's photos and videos, then its courts'. Each item says what it shows; the first of each group
 * cannot move up, and the venue's first is marked as its cover.
 */
final class ManagedMediaAdapter extends ListAdapter<CourtMedia, ManagedMediaAdapter.ViewHolder> {
    interface Listener {
        void onMediaOpen(CourtMedia media);

        void onMediaMoveFirst(CourtMedia media);

        void onMediaDelete(CourtMedia media);
    }

    private static final DiffUtil.ItemCallback<CourtMedia> DIFF = new DiffUtil.ItemCallback<CourtMedia>() {
        @Override
        public boolean areItemsTheSame(@NonNull CourtMedia oldItem, @NonNull CourtMedia newItem) {
            return oldItem.getId().equals(newItem.getId());
        }

        // Positions decide the cover and the move button, so a reordered list rebinds every row.
        @Override
        public boolean areContentsTheSame(@NonNull CourtMedia oldItem, @NonNull CourtMedia newItem) {
            return false;
        }
    };

    private final ImageLoader imageLoader;
    private final Listener listener;
    private Map<String, String> courtNames = Collections.emptyMap();
    private boolean enabled = true;

    ManagedMediaAdapter(ImageLoader imageLoader, Listener listener) {
        super(DIFF);
        this.imageLoader = imageLoader;
        this.listener = listener;
    }

    /** Court unit id to name, to say which court an item shows. */
    void setCourtNames(@NonNull Map<String, String> names) {
        courtNames = names;
        notifyItemRangeChanged(0, getItemCount());
    }

    /** Actions are disabled while a change is in flight. */
    void setEnabled(boolean enabled) {
        if (this.enabled != enabled) {
            this.enabled = enabled;
            notifyItemRangeChanged(0, getItemCount());
        }
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new ViewHolder(ItemManagedMediaBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        CourtMedia media = getItem(position);
        ItemManagedMediaBinding binding = holder.binding;
        Context context = binding.getRoot().getContext();
        int width = context.getResources().getDimensionPixelSize(R.dimen.media_manage_width);
        imageLoader.load(binding.mediaImage, media.getPreviewUrl(), width);
        boolean video = media.getKind() == MediaKind.VIDEO;
        binding.mediaPlay.setVisibility(video ? View.VISIBLE : View.GONE);

        String unitId = media.getCourtUnitId();
        String target = unitId == null
                ? context.getString(R.string.media_target_venue)
                : courtNames.containsKey(unitId) ? courtNames.get(unitId) : context.getString(R.string.media_target_court);
        binding.mediaTarget.setText(target);
        String kind = context.getString(video ? R.string.media_kind_video : R.string.media_kind_photo);
        String caption = media.getCaption();
        binding.mediaDetail.setText(caption == null || caption.trim().isEmpty()
                ? kind : context.getString(R.string.media_description_with_caption, kind, caption));

        boolean firstOfGroup = position == 0
                || !Objects.equals(getItem(position - 1).getCourtUnitId(), unitId);
        binding.mediaCover.setVisibility(firstOfGroup && unitId == null ? View.VISIBLE : View.GONE);
        binding.moveFirstButton.setVisibility(firstOfGroup ? View.INVISIBLE : View.VISIBLE);
        binding.moveFirstButton.setEnabled(enabled);
        binding.deleteButton.setEnabled(enabled);

        binding.mediaCard.setOnClickListener(v -> listener.onMediaOpen(media));
        binding.moveFirstButton.setOnClickListener(v -> listener.onMediaMoveFirst(media));
        binding.deleteButton.setOnClickListener(v -> listener.onMediaDelete(media));
    }

    static final class ViewHolder extends RecyclerView.ViewHolder {
        final ItemManagedMediaBinding binding;

        ViewHolder(ItemManagedMediaBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }
    }
}
