package com.sportmate.app.presentation.management;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.sportmate.app.R;
import com.sportmate.app.databinding.ItemCourtBookingBinding;
import com.sportmate.app.domain.model.Booking;
import com.sportmate.app.presentation.booking.BookingFormats;
import com.sportmate.app.presentation.common.MoneyFormats;
import com.sportmate.app.presentation.common.SportIcons;

import java.text.DateFormat;
import java.util.Locale;

/** A court's bookings in court-local time; tapping one offers the manager's actions. */
final class CourtBookingsAdapter extends ListAdapter<Booking, CourtBookingsAdapter.ViewHolder> {
    interface Listener {
        void onBookingSelected(Booking booking);
    }

    private static final DiffUtil.ItemCallback<Booking> DIFF = new DiffUtil.ItemCallback<Booking>() {
        @Override
        public boolean areItemsTheSame(@NonNull Booking oldItem, @NonNull Booking newItem) {
            return oldItem.getId().equals(newItem.getId());
        }

        @Override
        public boolean areContentsTheSame(@NonNull Booking oldItem, @NonNull Booking newItem) {
            return oldItem.getStatus().equals(newItem.getStatus())
                    && oldItem.getTotalPrice().compareTo(newItem.getTotalPrice()) == 0;
        }
    };

    private final Listener listener;
    private final Locale locale;
    private boolean actionsEnabled = true;

    CourtBookingsAdapter(Listener listener, Locale locale) {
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
        return new ViewHolder(ItemCourtBookingBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        Booking booking = getItem(position);
        ItemCourtBookingBinding binding = holder.binding;
        Context context = binding.getRoot().getContext();
        binding.when.setText(context.getString(R.string.booking_when,
                BookingFormats.date(booking.getLocalDate(), DateFormat.MEDIUM, locale),
                booking.getLocalStartTime(), booking.getLocalEndTime()));
        binding.sportName.setText(booking.getSport().getName());
        binding.sportIcon.setImageResource(SportIcons.forSlug(booking.getSport().getSlug()));
        binding.status.setText(BookingFormats.statusLabel(booking.getStatus()));
        binding.price.setText(context.getString(R.string.booking_total_value,
                MoneyFormats.amount(booking.getTotalPrice(), booking.getCurrency(), locale), booking.getCurrency()));
        binding.getRoot().setEnabled(actionsEnabled);
        binding.getRoot().setOnClickListener(v -> {
            if (actionsEnabled) {
                listener.onBookingSelected(booking);
            }
        });
    }

    static final class ViewHolder extends RecyclerView.ViewHolder {
        final ItemCourtBookingBinding binding;

        ViewHolder(ItemCourtBookingBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }
    }
}
