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
import com.sportmate.app.domain.model.CourtSlots;
import com.sportmate.app.domain.model.CourtSport;
import com.sportmate.app.domain.model.Slot;
import com.sportmate.app.domain.model.Sport;
import com.sportmate.app.domain.repository.CourtDiscoveryRepository;
import com.sportmate.app.domain.repository.SportRepository;
import com.sportmate.app.presentation.common.Event;
import com.sportmate.app.presentation.common.UiState;

import java.math.BigDecimal;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

import javax.inject.Inject;

import dagger.hilt.android.lifecycle.HiltViewModel;

/**
 * The slot grid: pick a sport and a day, see courts that offer the sport as rows of 30-minute
 * slots, and select consecutive free slots of one court. The app opens it for one court (from the
 * Book court list or the court's details), so the grid shows that court and offers only its
 * sports; without a court it shows every court offering the sport.
 */
@HiltViewModel
public final class BookCourtViewModel extends ViewModel {
    /** Optional navigation argument: show only this court. */
    public static final String ARG_COURT_ID = "courtId";
    /** Optional navigation argument: the sport to start with. */
    public static final String ARG_SPORT_ID = "sportId";
    /** How many days, from today, the date strip offers. */
    static final int DAYS_SHOWN = 14;

    /** The selected slots, ready to continue to the summary. */
    public static final class Choice {
        public final CourtSlots court;
        public final String date;
        public final List<Slot> slots;
        public final BigDecimal total;

        Choice(CourtSlots court, String date, List<Slot> slots) {
            this.court = court;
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
    private final SportRepository sportRepository;
    @Nullable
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
    public BookCourtViewModel(
            CourtDiscoveryRepository courts,
            SportRepository sportRepository,
            SavedStateHandle savedStateHandle) {
        this(courts, sportRepository, savedStateHandle, System.currentTimeMillis());
    }

    BookCourtViewModel(
            CourtDiscoveryRepository courts,
            SportRepository sportRepository,
            SavedStateHandle savedStateHandle,
            long nowMillis) {
        this.courts = courts;
        this.sportRepository = sportRepository;
        this.courtId = savedStateHandle.get(ARG_COURT_ID);
        this.initialSportId = savedStateHandle.get(ARG_SPORT_ID);
        this.dates = nextDays(nowMillis);
        date.setValue(dates.get(0));
        loadSports();
    }

    /** The court the grid is limited to, or null for every court. */
    @Nullable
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

    /** The grid. Success with no courts is the empty state. */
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

    /** Taps the slot at {@code index} of the court booked through {@code courtSportId}. */
    public void tapSlot(@NonNull String courtSportId, int index) {
        CourtSlots court = courtOf(courtSportId);
        if (court != null) {
            setSelection(SlotSelection.tap(selection.getValue(), court, index));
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

    private void loadSports() {
        sports.setValue(UiState.loading());
        if (courtId == null) {
            pendingSports = sportRepository.getSports(new ResultCallback<List<Sport>>() {
                @Override
                public void onSuccess(List<Sport> result) {
                    onSportsLoaded(result);
                }

                @Override
                public void onError(@NonNull AppError error) {
                    sports.setValue(UiState.error(error));
                }
            });
            return;
        }
        pendingSports = courts.getCourtSports(courtId, new ResultCallback<List<CourtSport>>() {
            @Override
            public void onSuccess(List<CourtSport> result) {
                List<Sport> offered = new ArrayList<>();
                for (CourtSport courtSport : result) {
                    offered.add(courtSport.getSport());
                }
                onSportsLoaded(offered);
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
        pendingAvailability = courts.getAvailability(sport, day, new ResultCallback<CourtAvailability>() {
            @Override
            public void onSuccess(CourtAvailability result) {
                if (generation == availabilityGeneration) {
                    availability.setValue(UiState.success(limitToCourt(result)));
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

    private CourtAvailability limitToCourt(CourtAvailability result) {
        if (courtId == null) {
            return result;
        }
        List<CourtSlots> only = new ArrayList<>();
        for (CourtSlots court : result.getCourts()) {
            if (court.getCourt().getId().equals(courtId)) {
                only.add(court);
            }
        }
        return new CourtAvailability(result.getDate(), result.getSport(), result.getSlotMinutes(),
                Collections.unmodifiableList(only));
    }

    private void setSelection(@Nullable SlotSelection value) {
        selection.setValue(value);
        CourtSlots court = value == null ? null : courtOf(value.courtSportId);
        List<Slot> chosen = court == null ? Collections.emptyList() : value.slotsOf(court);
        choice.setValue(chosen.isEmpty() ? null : new Choice(court, date.getValue(), chosen));
    }

    @Nullable
    private CourtSlots courtOf(String courtSportId) {
        UiState<CourtAvailability> state = availability.getValue();
        if (state == null || state.getData() == null) {
            return null;
        }
        for (CourtSlots court : state.getData().getCourts()) {
            if (court.getCourtSportId().equals(courtSportId)) {
                return court;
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
