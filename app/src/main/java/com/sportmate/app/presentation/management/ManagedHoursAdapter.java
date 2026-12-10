package com.sportmate.app.presentation.management;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.sportmate.app.R;
import com.sportmate.app.databinding.ItemManagedHourBinding;
import com.sportmate.app.domain.model.ManagedOperatingHour;
import com.sportmate.app.presentation.courts.CourtFormats;

/** A court's weekly periods in the backend's order; tapping one edits or deletes it. */
final class ManagedHoursAdapter extends ListAdapter<ManagedOperatingHour, ManagedHoursAdapter.ViewHolder> {
    interface Listener {
        void onHourSelected(ManagedOperatingHour hour);
    }

    private static final DiffUtil.ItemCallback<ManagedOperatingHour> DIFF = new DiffUtil.ItemCallback<ManagedOperatingHour>() {
        @Override
        public boolean areItemsTheSame(@NonNull ManagedOperatingHour oldItem, @NonNull ManagedOperatingHour newItem) {
            return oldItem.getId().equals(newItem.getId());
        }

        @Override
        public boolean areContentsTheSame(@NonNull ManagedOperatingHour oldItem, @NonNull ManagedOperatingHour newItem) {
            return oldItem.getDay().equals(newItem.getDay())
                    && oldItem.getOpensAt().equals(newItem.getOpensAt())
                    && oldItem.getClosesAt().equals(newItem.getClosesAt());
        }
    };

    private final Listener listener;
    private boolean actionsEnabled = true;

    ManagedHoursAdapter(Listener listener) {
        super(DIFF);
        this.listener = listener;
    }

    void setActionsEnabled(boolean enabled) {
        if (actionsEnabled != enabled) {
            actionsEnabled = enabled;
            notifyItemRangeChanged(0, getItemCount());
        }
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new ViewHolder(ItemManagedHourBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        ManagedOperatingHour hour = getItem(position);
        ItemManagedHourBinding binding = holder.binding;
        Context context = binding.getRoot().getContext();
        binding.day.setText(CourtFormats.dayLabel(hour.getDay()));
        binding.period.setText(context.getString(R.string.court_hours_period, hour.getOpensAt(), hour.getClosesAt()));
        binding.getRoot().setEnabled(actionsEnabled);
        binding.getRoot().setOnClickListener(v -> {
            if (actionsEnabled) {
                listener.onHourSelected(hour);
            }
        });
    }

    static final class ViewHolder extends RecyclerView.ViewHolder {
        final ItemManagedHourBinding binding;

        ViewHolder(ItemManagedHourBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }
    }
}
