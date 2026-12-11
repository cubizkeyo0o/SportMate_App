package com.sportmate.app.presentation.booking;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.SavedStateHandle;
import androidx.lifecycle.ViewModel;

import com.sportmate.app.domain.common.AppError;
import com.sportmate.app.domain.common.Cancellable;
import com.sportmate.app.domain.common.ResultCallback;
import com.sportmate.app.domain.model.Booking;
import com.sportmate.app.domain.model.BookingStatus;
import com.sportmate.app.domain.model.Court;
import com.sportmate.app.domain.model.CourtUnit;
import com.sportmate.app.domain.model.NewBooking;
import com.sportmate.app.domain.repository.BookingRepository;
import com.sportmate.app.domain.repository.CourtDiscoveryRepository;
import com.sportmate.app.presentation.common.Event;
import com.sportmate.app.presentation.common.UiState;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.TimeZone;

import javax.inject.Inject;

import dagger.hilt.android.lifecycle.HiltViewModel;

/**
 * Reviews the chosen bookings (one or more courts and times at one venue, possibly on several days)
 * and creates them. Venue, court units, sports and prices are reloaded from court discovery rather
 * than passed along, so the summary reflects the backend's current data. The bookings are created at
 * most once per summary, whatever the user taps or however the screen is recreated.
 *
 * <p>One booking is created on its own and then opened, where it is paid. Several are created
 * together, all or nothing; they are then shown as held here and paid together with "Pay all".
 */
@HiltViewModel
public final class BookingSummaryViewModel extends ViewModel {
    public static final String ARG_COURT_ID = "courtId";
    /** The chosen bookings as four arrays of the same length, one entry per booking. */
    public static final String ARG_COURT_UNIT_IDS = "courtUnitIds";
    public static final String ARG_DATES = "dates";
    public static final String ARG_START_TIMES = "startTimes";
    public static final String ARG_END_TIMES = "endTimes";

    /** What the summary shows: the venue and every chosen booking. */
    public static final class Summary {
        public final String courtName;
        public final String timeZoneId;
        public final List<BookingSummary> items;
        /** Preview only; the backend's prices are authoritative. */
        public final BigDecimal estimatedTotal;
        public final String currency;

        Summary(String courtName, String timeZoneId, List<BookingSummary> items) {
            this.courtName = courtName;
            this.timeZoneId = timeZoneId;
            this.items = items;
            BigDecimal sum = BigDecimal.ZERO;
            for (BookingSummary item : items) {
                sum = sum.add(item.estimatedTotal);
            }
            this.estimatedTotal = sum;
            this.currency = items.get(0).currency;
        }
    }

    /** How "Pay all" ended. */
    public static final class PayResult {
        public final int paid;
        public final int failed;
        /** The first failure, or null when everything was paid. */
        @Nullable
        public final AppError error;

        PayResult(int paid, int failed, @Nullable AppError error) {
            this.paid = paid;
            this.failed = failed;
            this.error = error;
        }
    }

    private final CourtDiscoveryRepository courts;
    private final BookingRepository bookings;
    private final String courtId;
    @Nullable
    private final String[] courtUnitIds;
    @Nullable
    private final String[] dates;
    @Nullable
    private final String[] startTimes;
    @Nullable
    private final String[] endTimes;
    private final MutableLiveData<UiState<Summary>> summary = new MutableLiveData<>();
    private final MutableLiveData<Boolean> submitting = new MutableLiveData<>(false);
    private final MutableLiveData<AppError> createError = new MutableLiveData<>();
    private final MutableLiveData<Event<String>> created = new MutableLiveData<>();
    private final MutableLiveData<List<Booking>> held = new MutableLiveData<>();
    private final MutableLiveData<Boolean> paying = new MutableLiveData<>(false);
    private final MutableLiveData<Event<PayResult>> payResult = new MutableLiveData<>();
    private Court court;
    private List<CourtUnit> units;
    private String createdBookingId;
    private Cancellable pendingCourt;
    private Cancellable pendingUnits;
    private int loadGeneration;

    @Inject
    public BookingSummaryViewModel(
            CourtDiscoveryRepository courts,
            BookingRepository bookings,
            SavedStateHandle savedStateHandle) {
        this.courts = courts;
        this.bookings = bookings;
        this.courtId = savedStateHandle.get(ARG_COURT_ID);
        this.courtUnitIds = savedStateHandle.get(ARG_COURT_UNIT_IDS);
        this.dates = savedStateHandle.get(ARG_DATES);
        this.startTimes = savedStateHandle.get(ARG_START_TIMES);
        this.endTimes = savedStateHandle.get(ARG_END_TIMES);
        load();
    }

    public LiveData<UiState<Summary>> getSummary() {
        return summary;
    }

    public LiveData<Boolean> getSubmitting() {
        return submitting;
    }

    /** The last create failure, cleared when a new attempt starts. */
    public LiveData<AppError> getCreateError() {
        return createError;
    }

    /** Fires once with the new booking's id, when a single booking was created. */
    public LiveData<Event<String>> getCreated() {
        return created;
    }

    /** The bookings created together (Pending, on hold), updated as they are paid; null before. */
    public LiveData<List<Booking>> getHeld() {
        return held;
    }

    public LiveData<Boolean> getPaying() {
        return paying;
    }

    /** Fires once when "Pay all" has gone through every held booking. */
    public LiveData<Event<PayResult>> getPayResult() {
        return payResult;
    }

    public void retry() {
        UiState<Summary> current = summary.getValue();
        if (current != null && current.getStatus() == UiState.Status.ERROR) {
            load();
        }
    }

    /** Creates the Pending booking(s). Ignored while a request runs or once they exist. */
    public void confirm() {
        UiState<Summary> state = summary.getValue();
        if (state == null || state.getStatus() != UiState.Status.SUCCESS || state.getData() == null
                || Boolean.TRUE.equals(submitting.getValue()) || isCreated()) {
            return;
        }
        List<BookingSummary> items = state.getData().items;
        submitting.setValue(true);
        createError.setValue(null);
        // An in-flight create is never cancelled: the backend may already have created the bookings.
        if (items.size() == 1) {
            BookingSummary only = items.get(0);
            bookings.createBooking(only.courtUnitId, only.startsAtUtcMillis, only.endsAtUtcMillis,
                    new ResultCallback<Booking>() {
                        @Override
                        public void onSuccess(Booking booking) {
                            createdBookingId = booking.getId();
                            submitting.setValue(false);
                            created.setValue(new Event<>(booking.getId()));
                        }

                        @Override
                        public void onError(@NonNull AppError error) {
                            onCreateFailed(error);
                        }
                    });
            return;
        }
        List<NewBooking> requested = new ArrayList<>();
        for (BookingSummary item : items) {
            requested.add(new NewBooking(item.courtUnitId, item.startsAtUtcMillis, item.endsAtUtcMillis));
        }
        bookings.createBookings(requested, new ResultCallback<List<Booking>>() {
            @Override
            public void onSuccess(List<Booking> result) {
                submitting.setValue(false);
                held.setValue(Collections.unmodifiableList(new ArrayList<>(result)));
            }

            @Override
            public void onError(@NonNull AppError error) {
                onCreateFailed(error);
            }
        });
    }

    /**
     * Mock-pays every held booking that is still Pending, one after another. A booking that cannot be
     * paid (for example its hold ran out) does not stop the others.
     */
    public void payAll() {
        List<Booking> current = held.getValue();
        if (current == null || Boolean.TRUE.equals(paying.getValue())) {
            return;
        }
        paying.setValue(true);
        payFrom(0, 0, 0, null);
    }

    /** Whether the booking(s) of this summary have been created. */
    public boolean isCreated() {
        return createdBookingId != null || held.getValue() != null;
    }

    @Override
    protected void onCleared() {
        cancel(pendingCourt);
        cancel(pendingUnits);
        // An in-flight create or payment is not cancelled: the backend may already have done it.
    }

    private void onCreateFailed(AppError error) {
        submitting.setValue(false);
        createError.setValue(error);
    }

    private void payFrom(int index, int paid, int failed, @Nullable AppError firstError) {
        List<Booking> current = held.getValue();
        if (current == null || index >= current.size()) {
            paying.setValue(false);
            payResult.setValue(new Event<>(new PayResult(paid, failed, firstError)));
            return;
        }
        Booking booking = current.get(index);
        if (booking.getStatus() != BookingStatus.PENDING) {
            boolean done = booking.getStatus() == BookingStatus.CONFIRMED;
            payFrom(index + 1, paid + (done ? 1 : 0), failed + (done ? 0 : 1), firstError);
            return;
        }
        bookings.pay(booking.getId(), new ResultCallback<Booking>() {
            @Override
            public void onSuccess(Booking result) {
                replace(index, result);
                payFrom(index + 1, paid + 1, failed, firstError);
            }

            @Override
            public void onError(@NonNull AppError error) {
                payFrom(index + 1, paid, failed + 1, firstError != null ? firstError : error);
            }
        });
    }

    private void replace(int index, Booking booking) {
        List<Booking> current = held.getValue();
        if (current != null) {
            List<Booking> updated = new ArrayList<>(current);
            updated.set(index, booking);
            held.setValue(Collections.unmodifiableList(updated));
        }
    }

    private boolean argumentsValid() {
        return courtId != null && courtUnitIds != null && dates != null && startTimes != null && endTimes != null
                && courtUnitIds.length > 0 && dates.length == courtUnitIds.length
                && startTimes.length == courtUnitIds.length && endTimes.length == courtUnitIds.length;
    }

    private void load() {
        if (!argumentsValid()) {
            summary.setValue(UiState.error(AppError.of(AppError.Kind.NOT_FOUND)));
            return;
        }
        int generation = ++loadGeneration;
        court = null;
        units = null;
        summary.setValue(UiState.loading());
        pendingCourt = courts.getCourt(courtId, new ResultCallback<Court>() {
            @Override
            public void onSuccess(Court result) {
                if (generation == loadGeneration) {
                    court = result;
                    onLoaded(generation);
                }
            }

            @Override
            public void onError(@NonNull AppError error) {
                onFailed(generation, error);
            }
        });
        pendingUnits = courts.getCourtUnits(courtId, new ResultCallback<List<CourtUnit>>() {
            @Override
            public void onSuccess(List<CourtUnit> result) {
                if (generation == loadGeneration) {
                    units = result;
                    onLoaded(generation);
                }
            }

            @Override
            public void onError(@NonNull AppError error) {
                onFailed(generation, error);
            }
        });
    }

    private void onLoaded(int generation) {
        UiState<Summary> current = summary.getValue();
        if (generation != loadGeneration || court == null || units == null
                || (current != null && current.getStatus() == UiState.Status.ERROR)) {
            return;
        }
        TimeZone zone = TimeZone.getTimeZone(court.getTimeZoneId());
        List<BookingSummary> items = new ArrayList<>();
        for (int i = 0; i < courtUnitIds.length; i++) {
            BookingSummary item = item(zone, courtUnitIds[i], dates[i], startTimes[i], endTimes[i]);
            if (item == null) {
                // A court unit is no longer bookable, or the times cannot be booked at this venue.
                summary.setValue(UiState.error(AppError.of(AppError.Kind.NOT_FOUND)));
                return;
            }
            items.add(item);
        }
        summary.setValue(UiState.success(new Summary(court.getName(), court.getTimeZoneId(),
                Collections.unmodifiableList(items))));
    }

    @Nullable
    private BookingSummary item(TimeZone zone, String courtUnitId, String date, String startTime, String endTime) {
        CourtUnit chosen = null;
        for (CourtUnit unit : units) {
            if (unit.getId().equals(courtUnitId)) {
                chosen = unit;
            }
        }
        Long start = date == null || startTime == null ? null : BookingTimes.toInstant(date, startTime, zone);
        Long end = date == null || endTime == null ? null : BookingTimes.toInstant(date, endTime, zone);
        if (chosen == null || start == null || end == null) {
            return null;
        }
        return new BookingSummary(court.getName(), court.getTimeZoneId(), chosen.getId(), chosen.getName(),
                chosen.getSport().getName(), chosen.getPricePerHour(), chosen.getCurrency(), date, startTime, endTime,
                start, end, SlotPricing.estimate(chosen.getPricePerHour(), chosen.getPricePeriods(),
                        BookingTimes.weekdayOf(date), startTime, endTime));
    }

    private void onFailed(int generation, AppError error) {
        UiState<Summary> current = summary.getValue();
        if (generation != loadGeneration || (current != null && current.getStatus() == UiState.Status.ERROR)) {
            return;
        }
        cancel(pendingCourt);
        cancel(pendingUnits);
        summary.setValue(UiState.error(error));
    }

    private static void cancel(Cancellable cancellable) {
        if (cancellable != null) {
            cancellable.cancel();
        }
    }
}
