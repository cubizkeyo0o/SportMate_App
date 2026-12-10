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
 * courts of that sport as rows of 30-minute slots, and select consecutive free slots of one court.
 * The app opens it from the Book court list or the venue's details.
 */
@HiltViewModel
public final class BookCourtViewModel extends ViewModel {
    /** Required navigation argument: the venue. */
    public static final String ARG_COURT_ID = "courtId";
    /** Optional navigation argument: the sport to start with. */
    public static final String ARG_SPORT_ID = "sportId";
    /** How many days, from today, the date strip offers. */
    static final int DAYS_SHOWN = 14;

    /** The selected slots, ready to continue to the summary. */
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
    private final MutableLiveData<SlotSelection> selection = new MutableLiveData<>();
    private final MutableLiveData<Choice> choice = new MutableLiveData<>();
    private final MutableLiveData<Event<Choice>> showSummary = new MutableLiveData<>();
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

    /** The selected slots by index, or null. */
    public LiveData<SlotSelection> getSelection() {
        return selection;
    }

    /** The selected slots with their total, or null when nothing is selected. */
    public LiveData<Choice> getChoice() {
        return choice;
    }

    /** Fires once when the user continues with a selection. */
    public LiveData<Event<Choice>> getShowSummary() {
        return showSummary;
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

    /** Reloads the grid, keeping the sport and day. */
    public void refresh() {
        if (sportId.getValue() != null) {
            loadAvailability();
        }
    }

    public void selectSport(@NonNull String id) {
        if (!id.equals(sportId.getValue())) {
            sportId.setValue(id);
            loadAvailability();
        }
    }

    public void selectDate(@NonNull String value) {
        if (dates.contains(value) && !value.equals(date.getValue())) {
            date.setValue(value);
            loadAvailability();
        }
    }

    /** Taps the slot at {@code index} of the court unit {@code courtUnitId}. */
    public void tapSlot(@NonNull String courtUnitId, int index) {
        CourtUnitSlots unit = unitOf(courtUnitId);
        if (unit != null) {
            setSelection(SlotSelection.tap(selection.getValue(), unit, index));
        }
    }

    public void clearSelection() {
        setSelection(null);
    }

    public void continueToSummary() {
        Choice current = choice.getValue();
        if (current != null) {
            showSummary.setValue(new Event<>(current));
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
        setSelection(null);
        int generation = ++availabilityGeneration;
        availability.setValue(UiState.loading());
        pendingAvailability = courts.getAvailability(courtId, sport, day, new ResultCallback<CourtAvailability>() {
            @Override
            public void onSuccess(CourtAvailability result) {
                if (generation == availabilityGeneration) {
                    availability.setValue(UiState.success(result));
                }
            }

            @Override
            public void onError(@NonNull AppError error) {
                if (generation == availabilityGeneration) {
                    availability.setValue(UiState.error(error));
                }
            }
        });
    }

    private void setSelection(@Nullable SlotSelection value) {
        selection.setValue(value);
        CourtUnitSlots unit = value == null ? null : unitOf(value.courtUnitId);
        List<Slot> chosen = unit == null ? Collections.emptyList() : value.slotsOf(unit);
        choice.setValue(chosen.isEmpty() ? null : new Choice(unit, date.getValue(), chosen));
    }

    @Nullable
    private CourtUnitSlots unitOf(String courtUnitId) {
        UiState<CourtAvailability> state = availability.getValue();
        if (state == null || state.getData() == null) {
            return null;
        }
        for (CourtUnitSlots unit : state.getData().getUnits()) {
            if (unit.getCourtUnitId().equals(courtUnitId)) {
                return unit;
            }
        }
        return null;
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
