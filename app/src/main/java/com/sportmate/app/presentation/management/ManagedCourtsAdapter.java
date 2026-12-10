package com.sportmate.app.presentation.management;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.sportmate.app.R;
import com.sportmate.app.databinding.ItemManagedCourtBinding;
import com.sportmate.app.domain.model.Court;
import com.sportmate.app.domain.model.ManagedCourt;
import com.sportmate.app.presentation.courts.CourtFormats;

/** Managed courts, any status; tapping one opens its management screen. */
final class ManagedCourtsAdapter extends ListAdapter<ManagedCourt, ManagedCourtsAdapter.ViewHolder> {
    interface Listener {
        void onCourtSelected(ManagedCourt court);
    }

    private static final DiffUtil.ItemCallback<ManagedCourt> DIFF = new DiffUtil.ItemCallback<ManagedCourt>() {
        @Override
        public boolean areItemsTheSame(@NonNull ManagedCourt oldItem, @NonNull ManagedCourt newItem) {
            return oldItem.getId().equals(newItem.getId());
        }

        @Override
        public boolean areContentsTheSame(@NonNull ManagedCourt oldItem, @NonNull ManagedCourt newItem) {
            Court a = oldItem.getCourt();
            Court b = newItem.getCourt();
            return a.getName().equals(b.getName())
                    && a.getCity().equals(b.getCity())
                    && a.getAddress().equals(b.getAddress())
                    && a.getStatus().equals(b.getStatus());
        }
    };

    private final Listener listener;

    ManagedCourtsAdapter(Listener listener) {
        super(DIFF);
        this.listener = listener;
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new ViewHolder(ItemManagedCourtBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        ManagedCourt managed = getItem(position);
        Court court = managed.getCourt();
        ItemManagedCourtBinding binding = holder.binding;
        Context context = binding.getRoot().getContext();
        binding.courtName.setText(court.getName());
        binding.courtLocation.setText(context.getString(R.string.manage_court_location, court.getAddress(), court.getCity()));
        binding.courtStatus.setText(CourtFormats.statusLabel(court.getStatus()));
        binding.getRoot().setOnClickListener(v -> listener.onCourtSelected(managed));
    }

    static final class ViewHolder extends RecyclerView.ViewHolder {
        final ItemManagedCourtBinding binding;

        ViewHolder(ItemManagedCourtBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }
    }
}
