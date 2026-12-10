package com.sportmate.app.domain.repository;

import androidx.annotation.Nullable;

import com.sportmate.app.domain.common.Cancellable;
import com.sportmate.app.domain.common.ResultCallback;
import com.sportmate.app.domain.model.CourtDetails;
import com.sportmate.app.domain.model.CourtOwner;
import com.sportmate.app.domain.model.CourtStatus;
import com.sportmate.app.domain.model.ManagedCourt;
import com.sportmate.app.domain.model.ManagedCourtSport;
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

    /** Every sport of the court, offered or not, ordered by sport name. */
    Cancellable getCourtSports(String courtId, ResultCallback<List<ManagedCourtSport>> callback);

    /** CONFLICT if the sport was already added to the court. */
    Cancellable addCourtSport(
            String courtId,
            String sportId,
            BigDecimal pricePerHour,
            String currency,
            ResultCallback<ManagedCourtSport> callback);

    Cancellable updateCourtSport(
            String courtId,
            String sportId,
            BigDecimal pricePerHour,
            String currency,
            boolean active,
            ResultCallback<ManagedCourtSport> callback);

    /** Stops offering the sport; the record is kept. */
    Cancellable deactivateCourtSport(String courtId, String sportId, ResultCallback<Void> callback);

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

    /** Weekly prices of the court's sport, ordered by day (Sunday first) then start time. */
    Cancellable getPricePeriods(String courtId, String sportId, ResultCallback<List<ManagedPricePeriod>> callback);

    /** Times are court-local {@code "HH:mm"} on the hour or half hour. */
    Cancellable addPricePeriod(
            String courtId,
            String sportId,
            PricePeriod period,
            ResultCallback<ManagedPricePeriod> callback);

    Cancellable updatePricePeriod(
            String courtId,
            String sportId,
            String periodId,
            PricePeriod period,
            ResultCallback<ManagedPricePeriod> callback);

    Cancellable deletePricePeriod(String courtId, String sportId, String periodId, ResultCallback<Void> callback);
}
