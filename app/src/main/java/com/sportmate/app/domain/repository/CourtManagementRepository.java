package com.sportmate.app.domain.repository;

import androidx.annotation.Nullable;

import com.sportmate.app.domain.common.Cancellable;
import com.sportmate.app.domain.common.ResultCallback;
import com.sportmate.app.domain.model.CourtDetails;
import com.sportmate.app.domain.model.CourtOwner;
import com.sportmate.app.domain.model.CourtStatus;
import com.sportmate.app.domain.model.ManagedCourt;
import com.sportmate.app.domain.model.ManagedCourtUnit;
import com.sportmate.app.domain.model.ManagedOperatingHour;
import com.sportmate.app.domain.model.ManagedPricePeriod;
import com.sportmate.app.domain.model.PricePeriod;
import com.sportmate.app.domain.model.Weekday;

import java.math.BigDecimal;
import java.util.List;

/**
 * Court management for Admin (every court) and CourtOwner (assigned courts only). The backend
 * decides every permission: FORBIDDEN when the caller may not manage a court, NOT_FOUND when it does
 * not exist.
 */
public interface CourtManagementRepository {
    /** Ordered by name, including inactive courts. */
    Cancellable getManagedCourts(ResultCallback<List<ManagedCourt>> callback);

    Cancellable getCourt(String courtId, ResultCallback<ManagedCourt> callback);

    /** Admin only. The new court starts active. */
    Cancellable createCourt(String ownerId, CourtDetails details, ResultCallback<ManagedCourt> callback);

    /**
     * Replaces the court's details and status. {@code newOwnerId} is null to keep the owner; only an
     * Admin may change it.
     */
    Cancellable updateCourt(
            String courtId,
            CourtDetails details,
            CourtStatus status,
            @Nullable String newOwnerId,
            ResultCallback<ManagedCourt> callback);

    /** Admin only: the users who can be assigned as a court owner. */
    Cancellable getCourtOwners(ResultCallback<List<CourtOwner>> callback);

    /** Every court unit of the venue, active or not, ordered by name. */
    Cancellable getCourtUnits(String courtId, ResultCallback<List<ManagedCourtUnit>> callback);

    /** CONFLICT if the venue already has a court with this name (case ignored). */
    Cancellable addCourtUnit(
            String courtId,
            String name,
            String sportId,
            BigDecimal pricePerHour,
            String currency,
            ResultCallback<ManagedCourtUnit> callback);

    /** The sport of a court unit cannot change. CONFLICT if the new name is taken. */
    Cancellable updateCourtUnit(
            String courtId,
            String courtUnitId,
            String name,
            BigDecimal pricePerHour,
            String currency,
            boolean active,
            ResultCallback<ManagedCourtUnit> callback);

    /** Stops taking bookings on the court unit; the record is kept. */
    Cancellable deactivateCourtUnit(String courtId, String courtUnitId, ResultCallback<Void> callback);

    /** Ordered by day (Sunday first) then opening time. */
    Cancellable getOperatingHours(String courtId, ResultCallback<List<ManagedOperatingHour>> callback);

    /** Times are court-local {@code "HH:mm"}. CONFLICT if the period overlaps another that day. */
    Cancellable addOperatingHour(
            String courtId,
            Weekday day,
            String opensAt,
            String closesAt,
            ResultCallback<ManagedOperatingHour> callback);

    Cancellable updateOperatingHour(
            String courtId,
            String hourId,
            Weekday day,
            String opensAt,
            String closesAt,
            ResultCallback<ManagedOperatingHour> callback);

    Cancellable deleteOperatingHour(String courtId, String hourId, ResultCallback<Void> callback);

    /** Weekly prices of the court unit, ordered by day (Sunday first) then start time. */
    Cancellable getPricePeriods(String courtId, String courtUnitId, ResultCallback<List<ManagedPricePeriod>> callback);

    /** Times are court-local {@code "HH:mm"} on the hour or half hour. */
    Cancellable addPricePeriod(
            String courtId,
            String courtUnitId,
            PricePeriod period,
            ResultCallback<ManagedPricePeriod> callback);

    Cancellable updatePricePeriod(
            String courtId,
            String courtUnitId,
            String periodId,
            PricePeriod period,
            ResultCallback<ManagedPricePeriod> callback);

    Cancellable deletePricePeriod(String courtId, String courtUnitId, String periodId, ResultCallback<Void> callback);
}
