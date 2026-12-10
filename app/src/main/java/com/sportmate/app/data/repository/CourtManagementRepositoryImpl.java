package com.sportmate.app.data.repository;

import androidx.annotation.Nullable;

import com.sportmate.app.data.remote.ApiCallExecutor;
import com.sportmate.app.data.remote.api.CourtManagementApi;
import com.sportmate.app.data.remote.dto.CourtUnitRequestDto;
import com.sportmate.app.data.remote.dto.OperatingHourRequestDto;
import com.sportmate.app.data.remote.dto.PricePeriodRequestDto;
import com.sportmate.app.data.remote.dto.SaveCourtRequestDto;
import com.sportmate.app.data.remote.mapper.DtoMapper;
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
import com.sportmate.app.domain.repository.CourtManagementRepository;

import java.math.BigDecimal;
import java.util.List;

import javax.inject.Inject;
import javax.inject.Singleton;

@Singleton
public final class CourtManagementRepositoryImpl implements CourtManagementRepository {
    private final CourtManagementApi api;
    private final ApiCallExecutor executor;

    @Inject
    public CourtManagementRepositoryImpl(CourtManagementApi api, ApiCallExecutor executor) {
        this.api = api;
        this.executor = executor;
    }

    @Override
    public Cancellable getManagedCourts(ResultCallback<List<ManagedCourt>> callback) {
        return executor.execute(api.getCourts(), DtoMapper::toManagedCourts, callback);
    }

    @Override
    public Cancellable getCourt(String courtId, ResultCallback<ManagedCourt> callback) {
        return executor.execute(api.getCourt(courtId), DtoMapper::toManagedCourt, callback);
    }

    @Override
    public Cancellable createCourt(String ownerId, CourtDetails details, ResultCallback<ManagedCourt> callback) {
        return executor.execute(api.createCourt(request(details, ownerId, null)), DtoMapper::toManagedCourt, callback);
    }

    @Override
    public Cancellable updateCourt(
            String courtId,
            CourtDetails details,
            CourtStatus status,
            @Nullable String newOwnerId,
            ResultCallback<ManagedCourt> callback) {
        SaveCourtRequestDto request = request(details, newOwnerId, DtoMapper.toApiValue(status));
        return executor.execute(api.updateCourt(courtId, request), DtoMapper::toManagedCourt, callback);
    }

    @Override
    public Cancellable getCourtOwners(ResultCallback<List<CourtOwner>> callback) {
        return executor.execute(api.getCourtOwners(), DtoMapper::toCourtOwners, callback);
    }

    @Override
    public Cancellable getCourtUnits(String courtId, ResultCallback<List<ManagedCourtUnit>> callback) {
        return executor.execute(api.getCourtUnits(courtId), DtoMapper::toManagedCourtUnits, callback);
    }

    @Override
    public Cancellable addCourtUnit(
            String courtId,
            String name,
            String sportId,
            BigDecimal pricePerHour,
            String currency,
            ResultCallback<ManagedCourtUnit> callback) {
        CourtUnitRequestDto request = new CourtUnitRequestDto(name, sportId, pricePerHour, currency, null);
        return executor.execute(api.addCourtUnit(courtId, request), DtoMapper::toManagedCourtUnit, callback);
    }

    @Override
    public Cancellable updateCourtUnit(
            String courtId,
            String courtUnitId,
            String name,
            BigDecimal pricePerHour,
            String currency,
            boolean active,
            ResultCallback<ManagedCourtUnit> callback) {
        CourtUnitRequestDto request = new CourtUnitRequestDto(name, null, pricePerHour, currency, active);
        return executor.execute(
                api.updateCourtUnit(courtId, courtUnitId, request), DtoMapper::toManagedCourtUnit, callback);
    }

    @Override
    public Cancellable deactivateCourtUnit(String courtId, String courtUnitId, ResultCallback<Void> callback) {
        return executor.executeNoContent(api.deactivateCourtUnit(courtId, courtUnitId), callback);
    }

    @Override
    public Cancellable getOperatingHours(String courtId, ResultCallback<List<ManagedOperatingHour>> callback) {
        return executor.execute(api.getOperatingHours(courtId), DtoMapper::toManagedOperatingHours, callback);
    }

    @Override
    public Cancellable addOperatingHour(
            String courtId,
            Weekday day,
            String opensAt,
            String closesAt,
            ResultCallback<ManagedOperatingHour> callback) {
        OperatingHourRequestDto request = new OperatingHourRequestDto(day.ordinal(), opensAt, closesAt);
        return executor.execute(api.addOperatingHour(courtId, request), DtoMapper::toManagedOperatingHour, callback);
    }

    @Override
    public Cancellable updateOperatingHour(
            String courtId,
            String hourId,
            Weekday day,
            String opensAt,
            String closesAt,
            ResultCallback<ManagedOperatingHour> callback) {
        OperatingHourRequestDto request = new OperatingHourRequestDto(day.ordinal(), opensAt, closesAt);
        return executor.execute(
                api.updateOperatingHour(courtId, hourId, request), DtoMapper::toManagedOperatingHour, callback);
    }

    @Override
    public Cancellable deleteOperatingHour(String courtId, String hourId, ResultCallback<Void> callback) {
        return executor.executeNoContent(api.deleteOperatingHour(courtId, hourId), callback);
    }

    // Weekday is declared in the backend's order (Sunday = 0), so ordinal() is the day number.
    private static SaveCourtRequestDto request(CourtDetails details, @Nullable String ownerId, @Nullable String status) {
        return new SaveCourtRequestDto(
                ownerId,
                details.getName(),
                details.getDescription(),
                details.getAddress(),
                details.getCity(),
                details.getLatitude(),
                details.getLongitude(),
                details.getTimeZoneId(),
                status);
    }

    @Override
    public Cancellable getPricePeriods(
            String courtId, String courtUnitId, ResultCallback<List<ManagedPricePeriod>> callback) {
        return executor.execute(api.getPricePeriods(courtId, courtUnitId), DtoMapper::toManagedPricePeriods, callback);
    }

    @Override
    public Cancellable addPricePeriod(
            String courtId, String courtUnitId, PricePeriod period, ResultCallback<ManagedPricePeriod> callback) {
        return executor.execute(api.addPricePeriod(courtId, courtUnitId, toRequest(period)),
                DtoMapper::toManagedPricePeriod, callback);
    }

    @Override
    public Cancellable updatePricePeriod(
            String courtId,
            String courtUnitId,
            String periodId,
            PricePeriod period,
            ResultCallback<ManagedPricePeriod> callback) {
        return executor.execute(api.updatePricePeriod(courtId, courtUnitId, periodId, toRequest(period)),
                DtoMapper::toManagedPricePeriod, callback);
    }

    @Override
    public Cancellable deletePricePeriod(
            String courtId, String courtUnitId, String periodId, ResultCallback<Void> callback) {
        return executor.executeNoContent(api.deletePricePeriod(courtId, courtUnitId, periodId), callback);
    }

    private static PricePeriodRequestDto toRequest(PricePeriod period) {
        return new PricePeriodRequestDto(
                period.getDay().ordinal(), period.getStartsAt(), period.getEndsAt(), period.getPricePerHour());
    }
}
