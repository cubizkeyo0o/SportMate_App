package com.sportmate.app.presentation.booking;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.os.ConfigurationCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.NavController;
import androidx.navigation.NavOptions;
import androidx.navigation.fragment.NavHostFragment;

import com.sportmate.app.R;
import com.sportmate.app.databinding.FragmentBookingSummaryBinding;
import com.sportmate.app.domain.common.AppError;
import com.sportmate.app.domain.model.Booking;
import com.sportmate.app.domain.model.BookingStatus;
import com.sportmate.app.presentation.common.ErrorMessages;
import com.sportmate.app.presentation.common.Event;
import com.sportmate.app.presentation.common.GuestMode;
import com.sportmate.app.presentation.common.MoneyFormats;
import com.sportmate.app.presentation.common.UiState;
import com.sportmate.app.presentation.session.PendingBooking;
import com.sportmate.app.presentation.session.SessionManager;

import java.math.BigDecimal;
import java.text.DateFormat;
import java.util.List;
import java.util.Locale;

import javax.inject.Inject;

import dagger.hilt.android.AndroidEntryPoint;

/**
 * Reviews the chosen bookings and creates them as Pending. One booking then opens, to be paid there;
 * several are shown as held and paid together with "Pay all". A guest sees the same summary and
 * prices, but confirming asks them to log in or create an account; the choice is kept and the
 * summary reopens once they are signed in.
 */
@AndroidEntryPoint
public final class BookingSummaryFragment extends Fragment {
    @Inject
    SessionManager sessionManager;
    @Inject
    PendingBooking pendingBooking;

    private FragmentBookingSummaryBinding binding;
    private BookingSummaryViewModel viewModel;

    @Nullable
    @Override
    public View onCreateView(
            @NonNull LayoutInflater inflater,
            @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState) {
        binding = FragmentBookingSummaryBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        viewModel = new ViewModelProvider(this).get(BookingSummaryViewModel.class);
        binding.toolbar.setNavigationOnClickListener(v -> NavHostFragment.findNavController(this).navigateUp());
        binding.retryButton.setOnClickListener(v -> viewModel.retry());
        boolean guest = isGuest();
        binding.confirmButton.setText(guest ? R.string.booking_guest_confirm : R.string.booking_confirm);
        binding.guestNote.setVisibility(guest ? View.VISIBLE : View.GONE);
        binding.registerButton.setVisibility(guest ? View.VISIBLE : View.GONE);
        binding.confirmButton.setOnClickListener(v -> {
            if (isGuest()) {
                signInToBook(R.id.action_guest_to_login);
            } else {
                viewModel.confirm();
            }
        });
        binding.registerButton.setOnClickListener(v -> signInToBook(R.id.action_guest_to_register));
        binding.changeTimeButton.setOnClickListener(v -> NavHostFragment.findNavController(this).navigateUp());
        binding.payAllButton.setOnClickListener(v -> viewModel.payAll());
        binding.myBookingsButton.setOnClickListener(v -> openMyBookings());

        viewModel.getSummary().observe(getViewLifecycleOwner(), this::renderSummary);
        viewModel.getSubmitting().observe(getViewLifecycleOwner(), submitting -> renderSubmit());
        viewModel.getCreateError().observe(getViewLifecycleOwner(), error -> renderSubmit());
        viewModel.getCreated().observe(getViewLifecycleOwner(), this::openBooking);
        viewModel.getHeld().observe(getViewLifecycleOwner(), held -> renderHeld());
        viewModel.getPaying().observe(getViewLifecycleOwner(), paying -> renderHeld());
        viewModel.getPayResult().observe(getViewLifecycleOwner(), this::onPaid);
    }

    // Back here from Login or Register means the guest did not sign in: forget the kept choice.
    @Override
    public void onResume() {
        super.onResume();
        if (isGuest()) {
            pendingBooking.clear();
        }
    }

    private boolean isGuest() {
        return GuestMode.isGuest(sessionManager.getAuthState().getValue());
    }

    /** Keeps the choice for after sign-in, then opens Login or Register. */
    private void signInToBook(int action) {
        if (getArguments() == null) {
            return;
        }
        pendingBooking.set(getArguments());
        NavHostFragment.findNavController(this).navigate(action);
    }

    private void renderSummary(UiState<BookingSummaryViewModel.Summary> state) {
        UiState.Status status = state.getStatus();
        binding.progress.setVisibility(status == UiState.Status.LOADING ? View.VISIBLE : View.GONE);
        binding.errorGroup.setVisibility(status == UiState.Status.ERROR ? View.VISIBLE : View.GONE);
        binding.content.setVisibility(status == UiState.Status.SUCCESS ? View.VISIBLE : View.GONE);
        AppError error = state.getError();
        if (error != null) {
            boolean notFound = error.getKind() == AppError.Kind.NOT_FOUND;
            binding.errorMessage.setText(notFound
                    ? getString(R.string.booking_summary_unavailable)
                    : ErrorMessages.resolve(requireContext(), error));
            binding.retryButton.setVisibility(notFound ? View.GONE : View.VISIBLE);
        }
        BookingSummaryViewModel.Summary summary = state.getData();
        if (summary == null) {
            return;
        }
        Locale locale = locale();
        binding.venueValue.setText(summary.courtName);
        binding.timeZoneValue.setText(summary.timeZoneId);
        int count = summary.items.size();
        binding.itemsLabel.setText(getResources().getQuantityString(R.plurals.booking_summary_items, count, count));
        binding.itemsContainer.removeAllViews();
        int gap = getResources().getDimensionPixelSize(R.dimen.spacing_sm);
        for (BookingSummary item : summary.items) {
            TextView title = new TextView(requireContext());
            title.setTextAppearance(R.style.TextAppearance_SportMate_LabelLarge);
            title.setPadding(0, gap, 0, 0);
            title.setText(getString(R.string.booking_summary_item_title, item.courtUnitName, item.sportName));
            TextView detail = new TextView(requireContext());
            detail.setTextAppearance(R.style.TextAppearance_SportMate_Body);
            detail.setText(getString(R.string.booking_summary_item_time,
                    BookingFormats.date(item.date, DateFormat.MEDIUM, locale), item.startTime, item.endTime,
                    getResources().getQuantityString(R.plurals.booking_duration_minutes, (int) item.minutes,
                            item.minutes)));
            TextView price = new TextView(requireContext());
            price.setTextAppearance(R.style.TextAppearance_SportMate_Body);
            price.setText(getString(R.string.booking_choice_total,
                    MoneyFormats.amount(item.estimatedTotal, item.currency, locale), item.currency));
            binding.itemsContainer.addView(title);
            binding.itemsContainer.addView(detail);
            binding.itemsContainer.addView(price);
        }
        binding.estimateValue.setText(getString(R.string.booking_estimated_total,
                MoneyFormats.amount(summary.estimatedTotal, summary.currency, locale), summary.currency));
        if (!isGuest()) {
            binding.confirmButton.setText(count == 1
                    ? getString(R.string.booking_confirm) : getString(R.string.booking_confirm_many, count));
        }
        renderSubmit();
    }

    /** After several bookings were created: they are held until paid with "Pay all". */
    private void renderHeld() {
        List<Booking> held = viewModel.getHeld().getValue();
        binding.heldGroup.setVisibility(held == null ? View.GONE : View.VISIBLE);
        if (held == null) {
            return;
        }
        binding.confirmButton.setVisibility(View.GONE);
        binding.createError.setVisibility(View.GONE);
        binding.changeTimeButton.setVisibility(View.GONE);
        BigDecimal unpaid = BigDecimal.ZERO;
        String currency = held.get(0).getCurrency();
        int pending = 0;
        for (Booking booking : held) {
            if (booking.getStatus() == BookingStatus.PENDING) {
                unpaid = unpaid.add(booking.getTotalPrice());
                pending++;
            }
        }
        // Created together, so their holds end together; the earliest is what counts.
        Long holdEnds = null;
        for (Booking booking : held) {
            Long ends = booking.getHoldExpiresAtUtcMillis();
            if (ends != null && (holdEnds == null || ends < holdEnds)) {
                holdEnds = ends;
            }
        }
        String items = getResources().getQuantityString(R.plurals.booking_summary_items, held.size(), held.size());
        binding.heldMessage.setText(holdEnds == null ? items : getString(R.string.booking_held_message, items,
                BookingFormats.courtDateTime(holdEnds, held.get(0).getTimeZoneId(), locale())));
        boolean paying = Boolean.TRUE.equals(viewModel.getPaying().getValue());
        binding.payAllButton.setText(getString(R.string.booking_pay_all,
                MoneyFormats.amount(unpaid, currency, locale()), currency));
        binding.payAllButton.setEnabled(!paying && pending > 0);
        binding.payAllButton.setVisibility(pending > 0 ? View.VISIBLE : View.GONE);
        binding.submitProgress.setVisibility(paying ? View.VISIBLE : View.GONE);
    }

    private void onPaid(Event<BookingSummaryViewModel.PayResult> event) {
        BookingSummaryViewModel.PayResult result = event.getContentIfNotHandled();
        if (result == null) {
            return;
        }
        if (result.failed == 0) {
            openMyBookings();
            return;
        }
        String reason = result.error == null ? "" : BookingMessages.forBooking(result.error).resolve(requireContext());
        binding.heldMessage.setText(getString(R.string.booking_pay_partial, result.paid, result.failed, reason));
    }

    private void openMyBookings() {
        NavController navController = NavHostFragment.findNavController(this);
        int popUpTo = inBackStack(navController, R.id.bookCourtFragment)
                ? R.id.bookCourtFragment : R.id.bookingSummaryFragment;
        navController.navigate(R.id.action_summary_to_my_bookings, null,
                new NavOptions.Builder().setPopUpTo(popUpTo, true).build());
    }

    private Locale locale() {
        return ConfigurationCompat.getLocales(getResources().getConfiguration()).get(0);
    }

    private void renderSubmit() {
        boolean submitting = Boolean.TRUE.equals(viewModel.getSubmitting().getValue());
        binding.submitProgress.setVisibility(submitting ? View.VISIBLE : View.GONE);
        // Stays disabled once the booking exists, so it can never be created twice.
        binding.confirmButton.setEnabled(!submitting && !viewModel.isCreated());

        AppError error = viewModel.getCreateError().getValue();
        binding.createError.setVisibility(error == null ? View.GONE : View.VISIBLE);
        UiState<BookingSummaryViewModel.Summary> state = viewModel.getSummary().getValue();
        boolean many = state != null && state.getData() != null && state.getData().items.size() > 1;
        binding.createError.setText(error == null ? null : (many ? BookingMessages.forCreateMany(error)
                : BookingMessages.forCreate(error)).resolve(requireContext()));
        boolean timeProblem = error != null
                && (error.getKind() == AppError.Kind.CONFLICT || error.getKind() == AppError.Kind.VALIDATION);
        binding.changeTimeButton.setVisibility(timeProblem ? View.VISIBLE : View.GONE);
        renderHeld();
    }

    private void openBooking(Event<String> event) {
        String bookingId = event.getContentIfNotHandled();
        if (bookingId == null) {
            return;
        }
        Bundle args = new Bundle();
        args.putString(BookingDetailViewModel.ARG_BOOKING_ID, bookingId);
        // Normally the grid and the summary are removed; a summary reopened after sign-in has no grid
        // below it, so only the summary is removed.
        NavController navController = NavHostFragment.findNavController(this);
        int popUpTo = inBackStack(navController, R.id.bookCourtFragment)
                ? R.id.bookCourtFragment : R.id.bookingSummaryFragment;
        navController.navigate(R.id.action_summary_to_booking_detail, args,
                new NavOptions.Builder().setPopUpTo(popUpTo, true).build());
    }

    private static boolean inBackStack(NavController navController, int destinationId) {
        try {
            navController.getBackStackEntry(destinationId);
            return true;
        } catch (IllegalArgumentException notInBackStack) {
            return false;
        }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
