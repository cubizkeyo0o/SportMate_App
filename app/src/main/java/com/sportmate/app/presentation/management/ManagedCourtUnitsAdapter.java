package com.sportmate.app.presentation.management;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.sportmate.app.R;
import com.sportmate.app.databinding.ItemManagedCourtUnitBinding;
import com.sportmate.app.domain.model.ManagedCourtUnit;
import com.sportmate.app.presentation.common.MoneyFormats;
import com.sportmate.app.presentation.common.SportIcons;

import java.util.Locale;

/** A venue's court units, open or closed; tapping one edits it, its button opens its prices by time. */
final class ManagedCourtUnitsAdapter extends ListAdapter<ManagedCourtUnit, ManagedCourtUnitsAdapter.ViewHolder> {
    interface Listener {
        void onSportSelected(ManagedCourtUnit sport);

        void onPricePeriodsSelected(ManagedCourtUnit sport);
    }

    private static final DiffUtil.ItemCallback<ManagedCourtUnit> DIFF = new DiffUtil.ItemCallback<ManagedCourtUnit>() {
        @Override
        public boolean areItemsTheSame(@NonNull ManagedCourtUnit oldItem, @NonNull ManagedCourtUnit newItem) {
            return oldItem.getId().equals(newItem.getId());
        }

        @Override
        public boolean areContentsTheSame(@NonNull ManagedCourtUnit oldItem, @NonNull ManagedCourtUnit newItem) {
            return oldItem.getName().equals(newItem.getName())
                    && oldItem.isActive() == newItem.isActive()
                    && oldItem.isSportActive() == newItem.isSportActive()
                    && oldItem.getCurrency().equals(newItem.getCurrency())
                    && oldItem.getPricePerHour().compareTo(newItem.getPricePerHour()) == 0;
        }
    };

    private final Listener listener;
    private final Locale locale;
    private boolean actionsEnabled = true;

    ManagedCourtUnitsAdapter(Listener listener, Locale locale) {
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
        return new ViewHolder(ItemManagedCourtUnitBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        ManagedCourtUnit sport = getItem(position);
        ItemManagedCourtUnitBinding binding = holder.binding;
        Context context = binding.getRoot().getContext();
        binding.sportName.setText(sport.getName());
        binding.sportIcon.setImageResource(SportIcons.forSlug(sport.getSport().getSlug()));
        binding.sportState.setText(context.getString(R.string.manage_unit_subtitle,
                sport.getSport().getName(), context.getString(stateLabel(sport))));
        binding.sportPrice.setText(context.getString(R.string.court_unit_price,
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

    static int stateLabel(ManagedCourtUnit sport) {
        if (sport.isActive()) {
            return R.string.manage_sport_state_offered;
        }
        return sport.isSportActive() ? R.string.manage_sport_state_not_offered : R.string.manage_sport_state_sport_inactive;
    }

    static final class ViewHolder extends RecyclerView.ViewHolder {
        final ItemManagedCourtUnitBinding binding;

        ViewHolder(ItemManagedCourtUnitBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }
    }
}
