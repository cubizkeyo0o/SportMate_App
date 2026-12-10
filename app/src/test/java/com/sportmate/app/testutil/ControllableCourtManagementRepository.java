package com.sportmate.app.testutil;

import androidx.annotation.Nullable;

import com.sportmate.app.domain.common.Cancellable;
import com.sportmate.app.domain.common.ResultCallback;
import com.sportmate.app.domain.model.Court;
import com.sportmate.app.domain.model.CourtDetails;
import com.sportmate.app.domain.model.CourtOwner;
import com.sportmate.app.domain.model.CourtStatus;
import com.sportmate.app.domain.model.ManagedCourt;
import com.sportmate.app.domain.model.ManagedCourtUnit;
import com.sportmate.app.domain.model.ManagedOperatingHour;
import com.sportmate.app.domain.model.ManagedPricePeriod;
import com.sportmate.app.domain.model.PricePeriod;
import com.sportmate.app.domain.model.Sport;
import com.sportmate.app.domain.model.Weekday;
import com.sportmate.app.domain.repository.CourtManagementRepository;

import java.math.BigDecimal;
import java.util.List;

/**
 * Records calls and keeps each callback so a test can complete it. Used for ViewModel state tests;
 * HTTP behaviour is covered against MockWebServer.
 */
public final class ControllableCourtManagementRepository implements CourtManagementRepository {
    public static final String COURT_ID = "7d4e2a10-5b3c-4f1e-9a8b-0c1d2e3f4a5b";
    public static final String OWNER_ID = "4f1c2d7e-8a8b-4d8e-9d52-2b1f0c1a7e11";

    public int listCalls;
    public int getCalls;
    public int createCalls;
    public int updateCalls;
    public int ownersCalls;
    public int sportsCalls;
    public int addSportCalls;
    public int updateSportCalls;
    public int hoursCalls;
    public int addHourCalls;
    public int updateHourCalls;
    public int deleteHourCalls;
    public int cancelled;

    public String lastCourtId;
    public String lastOwnerId;
    public CourtDetails lastDetails;
    public CourtStatus lastStatus;
    public String lastSportId;
    public String lastCourtUnitId;
    public String lastName;
    public BigDecimal lastPrice;
    public String lastCurrency;
    public Boolean lastActive;
    public String lastHourId;
    public Weekday lastDay;
    public String lastOpensAt;
    public String lastClosesAt;

    public ResultCallback<List<ManagedCourt>> listCallback;
    public ResultCallback<ManagedCourt> getCallback;
    public ResultCallback<ManagedCourt> saveCallback;
    public ResultCallback<List<CourtOwner>> ownersCallback;
    public ResultCallback<List<ManagedCourtUnit>> sportsCallback;
    public ResultCallback<ManagedCourtUnit> sportChangeCallback;
    public ResultCallback<List<ManagedOperatingHour>> hoursCallback;
    public ResultCallback<ManagedOperatingHour> hourChangeCallback;
    public ResultCallback<Void> deleteHourCallback;

    public static ManagedCourt court(String id, String ownerId, CourtStatus status) {
        return new ManagedCourt(new Court(id, "Court A", "Indoor", "12 Tran Hung Dao", "Hanoi",
                new BigDecimal("21.028511"), new BigDecimal("105.804817"), "Asia/Ho_Chi_Minh", status), ownerId);
    }

    public static ManagedCourt court() {
        return court(COURT_ID, OWNER_ID, CourtStatus.ACTIVE);
    }

    public static CourtOwner owner(String id, String name) {
        return new CourtOwner(id, name, name.toLowerCase() + "@example.com");
    }

    /** A court unit with id {@code "u-" + sportId}, named {@code name + " 1"}, of the sport {@code name}. */
    public static ManagedCourtUnit courtUnit(String sportId, String name, boolean active) {
        return new ManagedCourtUnit("u-" + sportId, name + " 1", new Sport(sportId, name, name.toLowerCase()), true,
                new BigDecimal("150000.00"), "VND", active);
    }

    public static ManagedOperatingHour hour(String id, Weekday day, String opensAt, String closesAt) {
        return new ManagedOperatingHour(id, day, opensAt, closesAt);
    }

    @Override
    public Cancellable getManagedCourts(ResultCallback<List<ManagedCourt>> callback) {
        listCalls++;
        listCallback = callback;
        return () -> cancelled++;
    }

    @Override
    public Cancellable getCourt(String courtId, ResultCallback<ManagedCourt> callback) {
        getCalls++;
        lastCourtId = courtId;
        getCallback = callback;
        return () -> cancelled++;
    }

    @Override
    public Cancellable createCourt(String ownerId, CourtDetails details, ResultCallback<ManagedCourt> callback) {
        createCalls++;
        lastOwnerId = ownerId;
        lastDetails = details;
        saveCallback = callback;
        return () -> cancelled++;
    }

    @Override
    public Cancellable updateCourt(String courtId, CourtDetails details, CourtStatus status,
            @Nullable String newOwnerId, ResultCallback<ManagedCourt> callback) {
        updateCalls++;
        lastCourtId = courtId;
        lastDetails = details;
        lastStatus = status;
        lastOwnerId = newOwnerId;
        saveCallback = callback;
        return () -> cancelled++;
    }

    @Override
    public Cancellable getCourtOwners(ResultCallback<List<CourtOwner>> callback) {
        ownersCalls++;
        ownersCallback = callback;
        return () -> cancelled++;
    }

    @Override
    public Cancellable getCourtUnits(String courtId, ResultCallback<List<ManagedCourtUnit>> callback) {
        sportsCalls++;
        lastCourtId = courtId;
        sportsCallback = callback;
        return () -> cancelled++;
    }

    @Override
    public Cancellable addCourtUnit(String courtId, String name, String sportId, BigDecimal pricePerHour,
            String currency, ResultCallback<ManagedCourtUnit> callback) {
        addSportCalls++;
        lastName = name;
        lastSportId = sportId;
        lastPrice = pricePerHour;
        lastCurrency = currency;
        sportChangeCallback = callback;
        return () -> cancelled++;
    }

    @Override
    public Cancellable updateCourtUnit(String courtId, String courtUnitId, String name, BigDecimal pricePerHour,
            String currency, boolean active, ResultCallback<ManagedCourtUnit> callback) {
        updateSportCalls++;
        lastCourtUnitId = courtUnitId;
        lastName = name;
        lastPrice = pricePerHour;
        lastCurrency = currency;
        lastActive = active;
        sportChangeCallback = callback;
        return () -> cancelled++;
    }

    @Override
    public Cancellable deactivateCourtUnit(String courtId, String courtUnitId, ResultCallback<Void> callback) {
        throw new UnsupportedOperationException("not used by the screens");
    }

    @Override
    public Cancellable getOperatingHours(String courtId, ResultCallback<List<ManagedOperatingHour>> callback) {
        hoursCalls++;
        lastCourtId = courtId;
        hoursCallback = callback;
        return () -> cancelled++;
    }

    @Override
    public Cancellable addOperatingHour(String courtId, Weekday day, String opensAt, String closesAt,
            ResultCallback<ManagedOperatingHour> callback) {
        addHourCalls++;
        lastDay = day;
        lastOpensAt = opensAt;
        lastClosesAt = closesAt;
        hourChangeCallback = callback;
        return () -> cancelled++;
    }

    @Override
    public Cancellable updateOperatingHour(String courtId, String hourId, Weekday day, String opensAt,
            String closesAt, ResultCallback<ManagedOperatingHour> callback) {
        updateHourCalls++;
        lastHourId = hourId;
        lastDay = day;
        lastOpensAt = opensAt;
        lastClosesAt = closesAt;
        hourChangeCallback = callback;
        return () -> cancelled++;
    }

    @Override
    public Cancellable deleteOperatingHour(String courtId, String hourId, ResultCallback<Void> callback) {
        deleteHourCalls++;
        lastHourId = hourId;
        deleteHourCallback = callback;
        return () -> cancelled++;
    }

    public int pricePeriodsCalls;
    public int addPriceCalls;
    public int updatePriceCalls;
    public int deletePriceCalls;
    public String lastPeriodId;
    public PricePeriod lastPeriod;
    public ResultCallback<List<ManagedPricePeriod>> pricePeriodsCallback;
    public ResultCallback<ManagedPricePeriod> priceChangeCallback;
    public ResultCallback<Void> deletePriceCallback;

    @Override
    public Cancellable getPricePeriods(String courtId, String courtUnitId, ResultCallback<List<ManagedPricePeriod>> callback) {
        pricePeriodsCalls++;
        lastCourtUnitId = courtUnitId;
        pricePeriodsCallback = callback;
        return () -> cancelled++;
    }

    @Override
    public Cancellable addPricePeriod(String courtId, String courtUnitId, PricePeriod period,
            ResultCallback<ManagedPricePeriod> callback) {
        addPriceCalls++;
        lastCourtUnitId = courtUnitId;
        lastPeriod = period;
        priceChangeCallback = callback;
        return () -> cancelled++;
    }

    @Override
    public Cancellable updatePricePeriod(String courtId, String courtUnitId, String periodId, PricePeriod period,
            ResultCallback<ManagedPricePeriod> callback) {
        updatePriceCalls++;
        lastCourtUnitId = courtUnitId;
        lastPeriodId = periodId;
        lastPeriod = period;
        priceChangeCallback = callback;
        return () -> cancelled++;
    }

    @Override
    public Cancellable deletePricePeriod(String courtId, String courtUnitId, String periodId, ResultCallback<Void> callback) {
        deletePriceCalls++;
        lastCourtUnitId = courtUnitId;
        lastPeriodId = periodId;
        deletePriceCallback = callback;
        return () -> cancelled++;
    }
}
