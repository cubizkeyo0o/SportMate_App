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
import com.sportmate.app.domain.model.CourtAvailability;
import com.sportmate.app.domain.model.CourtUnitSlots;
import com.sportmate.app.domain.model.CourtUnit;
import com.sportmate.app.domain.model.Slot;
import com.sportmate.app.domain.model.Sport;
import com.sportmate.app.domain.repository.CourtDiscoveryRepository;
import com.sportmate.app.presentation.common.Event;
import com.sportmate.app.presentation.common.UiState;

import java.math.BigDecimal;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import javax.inject.Inject;

import dagger.hilt.android.lifecycle.HiltViewModel;

/**
 * The slot grid of one venue: pick a sport (of the venue's courts) and a day, see the venue's
 * courts of that sport as rows of 30-minute slots, and select free slots. The selection is a list of
 * choices, each consecutive free slots of one court on one day; it is kept while the user moves
 * between days and sports, so several courts, times and days can be booked together (all at one
 * venue). The app opens it from the Book court list or the venue's details.
 */
@HiltViewModel
public final class BookCourtViewModel extends ViewModel {
    /** Required navigation argument: the venue. */
    public static final String ARG_COURT_ID = "courtId";
    /** Optional navigation argument: the sport to start with. */
    public static final String ARG_SPORT_ID = "sportId";
    /** How many days, from today, the date strip offers. */
    static final int DAYS_SHOWN = 14;

    /** The most choices booked together; the backend accepts at most this many bookings at once. */
    public static final int MAX_CHOICES = 20;

    /** One choice: consecutive free slots of one court unit on one day, with their total. */
    public static final class Choice {
        public final CourtUnitSlots unit;
        public final String date;
        public final List<Slot> slots;
        public final BigDecimal total;

        Choice(CourtUnitSlots unit, String date, List<Slot> slots) {
            this.unit = unit;
            this.date = date;
            this.slots = slots;
            this.total = SlotPricing.total(slots);
        }

        public String startTime() {
            return slots.get(0).getStartTime();
        }

        public String endTime() {
            return slots.get(slots.size() - 1).getEndTime();
        }
    }

    private final CourtDiscoveryRepository courts;
    @NonNull
    private final String courtId;
    private final List<String> dates;
    private final MutableLiveData<UiState<List<Sport>>> sports = new MutableLiveData<>();
    private final MutableLiveData<String> sportId = new MutableLiveData<>();
    private final MutableLiveData<String> date = new MutableLiveData<>();
    private final MutableLiveData<UiState<CourtAvailability>> availability = new MutableLiveData<>();
    private final MutableLiveData<List<SlotSelection>> selections =
            new MutableLiveData<>(Collections.<SlotSelection>emptyList());
    private final MutableLiveData<List<Choice>> choices = new MutableLiveData<>(Collections.<Choice>emptyList());
    private final MutableLiveData<Event<List<Choice>>> showSummary = new MutableLiveData<>();
    private final MutableLiveData<Event<List<Choice>>> choicesRemoved = new MutableLiveData<>();
    private final MutableLiveData<Event<Boolean>> limitReached = new MutableLiveData<>();
    /** Every choice, on any day or sport, ordered by day, start time and court. */
    private final List<Choice> cart = new ArrayList<>();
    /** The choice last tapped; tapping further on its court extends it. */
    @Nullable
    private Choice active;
    @Nullable
    private final String initialSportId;
    private Cancellable pendingSports;
    private Cancellable pendingAvailability;
    private int availabilityGeneration;

    @Inject
    public BookCourtViewModel(CourtDiscoveryRepository courts, SavedStateHandle savedStateHandle) {
        this(courts, savedStateHandle, System.currentTimeMillis());
    }

    BookCourtViewModel(CourtDiscoveryRepository courts, SavedStateHandle savedStateHandle, long nowMillis) {
        this.courts = courts;
        String id = savedStateHandle.get(ARG_COURT_ID);
        if (id == null) {
            throw new IllegalArgumentException("courtId is required");
        }
        this.courtId = id;
        this.initialSportId = savedStateHandle.get(ARG_SPORT_ID);
        this.dates = nextDays(nowMillis);
        date.setValue(dates.get(0));
        loadSports();
    }

    /** The venue of the grid. */
    @NonNull
    public String getCourtId() {
        return courtId;
    }

    /** The days the date strip offers ({@code "yyyy-MM-dd"}), today first. */
    public List<String> getDates() {
        return dates;
    }

    public LiveData<UiState<List<Sport>>> getSports() {
        return sports;
    }

    public LiveData<String> getSportId() {
        return sportId;
    }

    public LiveData<String> getDate() {
        return date;
    }

    /** The grid. Success with no court units is the empty state. */
    public LiveData<UiState<CourtAvailability>> getAvailability() {
        return availability;
    }

    /** The chosen slots on the shown grid (the day and sport shown), by index. */
    public LiveData<List<SlotSelection>> getSelections() {
        return selections;
    }

    /** Every choice, on any day, ordered by day, start time and court. Empty when nothing is chosen. */
    public LiveData<List<Choice>> getChoices() {
        return choices;
    }

    /** Fires once when choices were dropped because a reloaded grid shows their slots taken. */
    public LiveData<Event<List<Choice>>> getChoicesRemoved() {
        return choicesRemoved;
    }

    /** Fires once when a tap would add more than {@link #MAX_CHOICES} choices. */
    public LiveData<Event<Boolean>> getLimitReached() {
        return limitReached;
    }

    /** Fires once when the user continues with the choices. */
    public LiveData<Event<List<Choice>>> getShowSummary() {
        return showSummary;
    }

    /** The sum of the choices' totals. */
    @NonNull
    public static BigDecimal total(@NonNull List<Choice> list) {
        BigDecimal sum = BigDecimal.ZERO;
        for (Choice item : list) {
            sum = sum.add(item.total);
        }
        return sum;
    }

    /** The days with at least one choice. */
    @NonNull
    public Set<String> getChosenDates() {
        Set<String> days = new HashSet<>();
        for (Choice item : cart) {
            days.add(item.date);
        }
        return days;
    }

    public void retry() {
        UiState<List<Sport>> sportState = sports.getValue();
        if (sportState != null && sportState.getStatus() == UiState.Status.ERROR) {
            loadSports();
            return;
        }
        UiState<CourtAvailability> gridState = availability.getValue();
        if (gridState != null && gridState.getStatus() == UiState.Status.ERROR) {
            loadAvailability();
        }
    }

    /** Reloads the grid, keeping the sport, the day and the choices whose slots are still free. */
    public void refresh() {
        if (sportId.getValue() != null) {
            loadAvailability();
        }
    }

    public void selectSport(@NonNull String id) {
        if (!id.equals(sportId.getValue())) {
            sportId.setValue(id);
            // The choices stay: another sport's courts can be booked together with them.
            loadAvailability();
        }
    }

    public void selectDate(@NonNull String value) {
        if (dates.contains(value) && !value.equals(date.getValue())) {
            date.setValue(value);
            // The choices of other days stay, so several days can be booked together.
            loadAvailability();
        }
    }

    /**
     * Taps the slot at {@code index} of the court unit {@code courtUnitId} on the shown day. Tapping a
     * chosen slot shrinks or removes its choice (see {@link SlotSelection#tap}); tapping a free slot
     * on the court of the last tapped choice extends it when the slots between are free and not
     * chosen; any other free slot starts a new choice.
     */
    public void tapSlot(@NonNull String courtUnitId, int index) {
        CourtUnitSlots unit = unitOf(courtUnitId);
        String day = date.getValue();
        if (unit == null || day == null || index < 0 || index >= unit.getSlots().size()
                || !unit.getSlots().get(index).isFree()) {
            return;
        }
        Choice hit = null;
        for (Choice item : cart) {
            if (item.date.equals(day) && rangeOf(item, unit) != null && rangeOf(item, unit).contains(courtUnitId, index)) {
                hit = item;
            }
        }
        if (hit != null) {
            SlotSelection after = SlotSelection.tap(rangeOf(hit, unit), unit, index);
            cart.remove(hit);
            active = after == null ? null : add(unit, day, after);
        } else {
            SlotSelection extended = active != null && active.date.equals(day)
                    && active.unit.getCourtUnitId().equals(courtUnitId)
                    ? extend(rangeOf(active, unit), unit, index, day) : null;
            if (extended != null) {
                cart.remove(active);
                active = add(unit, day, extended);
            } else if (cart.size() >= MAX_CHOICES) {
                limitReached.setValue(new Event<>(true));
                return;
            } else {
                active = add(unit, day, new SlotSelection(courtUnitId, index, index));
            }
        }
        publish();
    }

    /** Removes every choice, on every day. */
    public void clearSelection() {
        cart.clear();
        active = null;
        publish();
    }

    public void continueToSummary() {
        if (!cart.isEmpty()) {
            showSummary.setValue(new Event<>(Collections.unmodifiableList(new ArrayList<>(cart))));
        }
    }

    @Override
    protected void onCleared() {
        cancel(pendingSports);
        cancel(pendingAvailability);
    }

    /** The distinct sports of the venue's courts, in court order. */
    private void loadSports() {
        sports.setValue(UiState.loading());
        pendingSports = courts.getCourtUnits(courtId, new ResultCallback<List<CourtUnit>>() {
            @Override
            public void onSuccess(List<CourtUnit> result) {
                List<Sport> offered = new ArrayList<>();
                Set<String> seen = new HashSet<>();
                for (CourtUnit unit : result) {
                    if (seen.add(unit.getSport().getId())) {
                        offered.add(unit.getSport());
                    }
                }
                onSportsLoaded(Collections.unmodifiableList(offered));
            }

            @Override
            public void onError(@NonNull AppError error) {
                sports.setValue(UiState.error(error));
            }
        });
    }

    private void onSportsLoaded(List<Sport> result) {
        sports.setValue(UiState.success(result));
        if (result.isEmpty()) {
            return;
        }
        String chosen = result.get(0).getId();
        String keep = sportId.getValue() != null ? sportId.getValue() : initialSportId;
        for (Sport sport : result) {
            if (sport.getId().equals(keep)) {
                chosen = keep;
            }
        }
        sportId.setValue(chosen);
        loadAvailability();
    }

    private void loadAvailability() {
        String sport = sportId.getValue();
        String day = date.getValue();
        if (sport == null || day == null) {
            return;
        }
        cancel(pendingAvailability);
        int generation = ++availabilityGeneration;
        availability.setValue(UiState.loading());
        publish();
        pendingAvailability = courts.getAvailability(courtId, sport, day, new ResultCallback<CourtAvailability>() {
            @Override
            public void onSuccess(CourtAvailability result) {
                if (generation == availabilityGeneration) {
                    availability.setValue(UiState.success(result));
                    reconcile(result, day);
                }
            }

            @Override
            public void onError(@NonNull AppError error) {
                if (generation == availabilityGeneration) {
                    availability.setValue(UiState.error(error));
                    publish();
                }
            }
        });
    }

    /**
     * Brings the day's choices on the grid's courts up to date with the new grid: their slots and
     * prices are taken from it, and choices whose slots are no longer all free are removed.
     */
    private void reconcile(CourtAvailability grid, String day) {
        List<Choice> removed = new ArrayList<>();
        for (Choice item : new ArrayList<>(cart)) {
            CourtUnitSlots unit = item.date.equals(day) ? find(grid, item.unit.getCourtUnitId()) : null;
            if (unit == null) {
                continue;
            }
            SlotSelection range = SlotSelection.ofTimes(unit, item.startTime(), item.endTime());
            cart.remove(item);
            if (range == null) {
                removed.add(item);
                if (item == active) {
                    active = null;
                }
            } else {
                Choice fresh = add(unit, day, range);
                if (item == active) {
                    active = fresh;
                }
            }
        }
        publish();
        if (!removed.isEmpty()) {
            choicesRemoved.setValue(new Event<>(Collections.unmodifiableList(removed)));
        }
    }

    /** Adds the slots of {@code range} on {@code unit} as a choice, in order, and returns it. */
    private Choice add(CourtUnitSlots unit, String day, SlotSelection range) {
        Choice item = new Choice(unit, day, Collections.unmodifiableList(new ArrayList<>(range.slotsOf(unit))));
        cart.add(item);
        Collections.sort(cart, (a, b) -> {
            int byDate = a.date.compareTo(b.date);
            if (byDate != 0) {
                return byDate;
            }
            int byStart = a.startTime().compareTo(b.startTime());
            return byStart != 0 ? byStart : a.unit.getName().compareTo(b.unit.getName());
        });
        return item;
    }

    /**
     * {@code range} grown to include {@code index}, or null when a slot in between is not free or is
     * part of another choice of that day.
     */
    @Nullable
    private SlotSelection extend(@Nullable SlotSelection range, CourtUnitSlots unit, int index, String day) {
        if (range == null) {
            return null;
        }
        int from = Math.min(range.from, index);
        int to = Math.max(range.to, index);
        for (int i = from; i <= to; i++) {
            if (!unit.getSlots().get(i).isFree()) {
                return null;
            }
            for (Choice other : cart) {
                SlotSelection otherRange = other == active || !other.date.equals(day) ? null : rangeOf(other, unit);
                if (otherRange != null && otherRange.contains(unit.getCourtUnitId(), i)) {
                    return null;
                }
            }
        }
        return new SlotSelection(unit.getCourtUnitId(), from, to);
    }

    /** The choice's slots on {@code unit}'s row of the shown grid, or null if it is on another court. */
    @Nullable
    private static SlotSelection rangeOf(Choice item, CourtUnitSlots unit) {
        if (!item.unit.getCourtUnitId().equals(unit.getCourtUnitId())) {
            return null;
        }
        List<Slot> slots = unit.getSlots();
        for (int i = 0; i < slots.size(); i++) {
            if (slots.get(i).getStartTime().equals(item.startTime())) {
                return new SlotSelection(unit.getCourtUnitId(), i, i + item.slots.size() - 1);
            }
        }
        return null;
    }

    /** Publishes the choices, and the shown grid's selections when it is loaded. */
    private void publish() {
        choices.setValue(Collections.unmodifiableList(new ArrayList<>(cart)));
        List<SlotSelection> shown = new ArrayList<>();
        UiState<CourtAvailability> state = availability.getValue();
        String day = date.getValue();
        if (state != null && state.getStatus() == UiState.Status.SUCCESS && state.getData() != null) {
            for (Choice item : cart) {
                CourtUnitSlots unit = item.date.equals(day) ? find(state.getData(), item.unit.getCourtUnitId()) : null;
                SlotSelection range = unit == null ? null : rangeOf(item, unit);
                if (range != null) {
                    shown.add(range);
                }
            }
        }
        selections.setValue(Collections.unmodifiableList(shown));
    }

    @Nullable
    private static CourtUnitSlots find(CourtAvailability grid, String courtUnitId) {
        for (CourtUnitSlots unit : grid.getUnits()) {
            if (unit.getCourtUnitId().equals(courtUnitId)) {
                return unit;
            }
        }
        return null;
    }

    @Nullable
    private CourtUnitSlots unitOf(String courtUnitId) {
        UiState<CourtAvailability> state = availability.getValue();
        return state == null || state.getData() == null ? null : find(state.getData(), courtUnitId);
    }

    /** Today and the following days on the phone's calendar; the backend checks the court's. */
    static List<String> nextDays(long nowMillis) {
        SimpleDateFormat format = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
        Calendar calendar = Calendar.getInstance();
        calendar.setTimeInMillis(nowMillis);
        List<String> days = new ArrayList<>();
        for (int i = 0; i < DAYS_SHOWN; i++) {
            format.setTimeZone(calendar.getTimeZone());
            days.add(format.format(calendar.getTime()));
            calendar.add(Calendar.DAY_OF_MONTH, 1);
        }
        return Collections.unmodifiableList(days);
    }

    private static void cancel(Cancellable cancellable) {
        if (cancellable != null) {
            cancellable.cancel();
        }
    }
}
