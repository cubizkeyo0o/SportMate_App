package com.sportmate.app.presentation.management;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.sportmate.app.R;
import com.sportmate.app.databinding.ItemManagedCourtSportBinding;
import com.sportmate.app.domain.model.ManagedCourtSport;
import com.sportmate.app.presentation.common.MoneyFormats;
import com.sportmate.app.presentation.common.SportIcons;

import java.util.Locale;

/** A court's configured sports, offered or not; tapping one edits it, its button opens its prices by time. */
final class ManagedCourtSportsAdapter extends ListAdapter<ManagedCourtSport, ManagedCourtSportsAdapter.ViewHolder> {
    interface Listener {
        void onSportSelected(ManagedCourtSport sport);

        void onPricePeriodsSelected(ManagedCourtSport sport);
    }

    private static final DiffUtil.ItemCallback<ManagedCourtSport> DIFF = new DiffUtil.ItemCallback<ManagedCourtSport>() {
        @Override
        public boolean areItemsTheSame(@NonNull ManagedCourtSport oldItem, @NonNull ManagedCourtSport newItem) {
            return oldItem.getSport().getId().equals(newItem.getSport().getId());
        }

        @Override
        public boolean areContentsTheSame(@NonNull ManagedCourtSport oldItem, @NonNull ManagedCourtSport newItem) {
            return oldItem.isActive() == newItem.isActive()
                    && oldItem.isSportActive() == newItem.isSportActive()
                    && oldItem.getCurrency().equals(newItem.getCurrency())
                    && oldItem.getPricePerHour().compareTo(newItem.getPricePerHour()) == 0;
        }
    };

    private final Listener listener;
    private final Locale locale;
    private boolean actionsEnabled = true;

    ManagedCourtSportsAdapter(Listener listener, Locale locale) {
        super(DIFF);
        this.listener = listener;
        this.locale = locale;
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
        return new ViewHolder(ItemManagedCourtSportBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        ManagedCourtSport sport = getItem(position);
        ItemManagedCourtSportBinding binding = holder.binding;
        Context context = binding.getRoot().getContext();
        binding.sportName.setText(sport.getSport().getName());
        binding.sportIcon.setImageResource(SportIcons.forSlug(sport.getSport().getSlug()));
        binding.sportState.setText(stateLabel(sport));
        binding.sportPrice.setText(context.getString(R.string.court_sport_price,
                MoneyFormats.amount(sport.getPricePerHour(), sport.getCurrency(), locale), sport.getCurrency()));
        binding.sportRow.setEnabled(actionsEnabled);
        binding.sportRow.setOnClickListener(v -> {
            if (actionsEnabled) {
                listener.onSportSelected(sport);
            }
        });
        binding.pricePeriodsButton.setEnabled(actionsEnabled);
        binding.pricePeriodsButton.setOnClickListener(v -> {
            if (actionsEnabled) {
                listener.onPricePeriodsSelected(sport);
            }
        });
    }

    static int stateLabel(ManagedCourtSport sport) {
        if (sport.isActive()) {
            return R.string.manage_sport_state_offered;
        }
        return sport.isSportActive() ? R.string.manage_sport_state_not_offered : R.string.manage_sport_state_sport_inactive;
    }

    static final class ViewHolder extends RecyclerView.ViewHolder {
        final ItemManagedCourtSportBinding binding;

        ViewHolder(ItemManagedCourtSportBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }
    }
}
