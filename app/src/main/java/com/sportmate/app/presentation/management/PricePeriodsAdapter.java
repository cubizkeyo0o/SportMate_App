package com.sportmate.app.presentation.management;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.sportmate.app.R;
import com.sportmate.app.databinding.ItemPricePeriodBinding;
import com.sportmate.app.domain.model.ManagedPricePeriod;
import com.sportmate.app.domain.model.PricePeriod;
import com.sportmate.app.presentation.common.MoneyFormats;
import com.sportmate.app.presentation.courts.CourtFormats;

import java.util.Locale;

/** A court-sport's price periods; tapping one edits or deletes it. */
final class PricePeriodsAdapter extends ListAdapter<ManagedPricePeriod, PricePeriodsAdapter.ViewHolder> {
    interface Listener {
        void onPeriodSelected(ManagedPricePeriod period);
    }

    private static final DiffUtil.ItemCallback<ManagedPricePeriod> DIFF = new DiffUtil.ItemCallback<ManagedPricePeriod>() {
        @Override
        public boolean areItemsTheSame(@NonNull ManagedPricePeriod oldItem, @NonNull ManagedPricePeriod newItem) {
            return oldItem.getId().equals(newItem.getId());
        }

        @Override
        public boolean areContentsTheSame(@NonNull ManagedPricePeriod oldItem, @NonNull ManagedPricePeriod newItem) {
            PricePeriod a = oldItem.getPeriod();
            PricePeriod b = newItem.getPeriod();
            return a.getDay().equals(b.getDay()) && a.getStartsAt().equals(b.getStartsAt())
                    && a.getEndsAt().equals(b.getEndsAt()) && a.getPricePerHour().compareTo(b.getPricePerHour()) == 0;
        }
    };

    private final Listener listener;
    private final String currency;
    private final Locale locale;
    private boolean actionsEnabled = true;

    PricePeriodsAdapter(Listener listener, String currency, Locale locale) {
        super(DIFF);
        this.listener = listener;
        this.currency = currency;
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
        return new ViewHolder(ItemPricePeriodBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        ManagedPricePeriod item = getItem(position);
        PricePeriod period = item.getPeriod();
        ItemPricePeriodBinding binding = holder.binding;
        Context context = binding.getRoot().getContext();
        binding.day.setText(CourtFormats.dayLabel(period.getDay()));
        binding.period.setText(context.getString(R.string.court_hours_period, period.getStartsAt(), period.getEndsAt()));
        binding.price.setText(context.getString(R.string.court_sport_price,
                MoneyFormats.amount(period.getPricePerHour(), currency, locale), currency));
        binding.getRoot().setEnabled(actionsEnabled);
        binding.getRoot().setOnClickListener(v -> {
            if (actionsEnabled) {
                listener.onPeriodSelected(item);
            }
        });
    }

    static final class ViewHolder extends RecyclerView.ViewHolder {
        final ItemPricePeriodBinding binding;

        ViewHolder(ItemPricePeriodBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }
    }
}
