package com.sportmate.app.data.repository;

import com.sportmate.app.data.remote.ApiCallExecutor;
import com.sportmate.app.data.remote.api.CourtDiscoveryApi;
import com.sportmate.app.data.remote.mapper.DtoMapper;
import com.sportmate.app.domain.common.Cancellable;
import com.sportmate.app.domain.common.ResultCallback;
import com.sportmate.app.domain.model.Court;
import com.sportmate.app.domain.model.CourtAvailability;
import com.sportmate.app.domain.model.CourtUnit;
import com.sportmate.app.domain.model.OperatingHour;
import com.sportmate.app.domain.repository.CourtDiscoveryRepository;

import java.util.List;

import javax.inject.Inject;
import javax.inject.Singleton;

@Singleton
public final class CourtDiscoveryRepositoryImpl implements CourtDiscoveryRepository {
    private final CourtDiscoveryApi api;
    private final ApiCallExecutor executor;

    @Inject
    public CourtDiscoveryRepositoryImpl(CourtDiscoveryApi api, ApiCallExecutor executor) {
        this.api = api;
        this.executor = executor;
    }

    @Override
    public Cancellable getCourts(ResultCallback<List<Court>> callback) {
        return executor.execute(api.getCourts(null), DtoMapper::toCourts, callback);
    }

    @Override
    public Cancellable getCourtsForSport(String sportId, ResultCallback<List<Court>> callback) {
        return executor.execute(api.getCourts(sportId), DtoMapper::toCourts, callback);
    }

    @Override
    public Cancellable getAvailability(
            String courtId, String sportId, String date, ResultCallback<CourtAvailability> callback) {
        return executor.execute(api.getAvailability(courtId, sportId, date), DtoMapper::toCourtAvailability, callback);
    }

    @Override
    public Cancellable getCourt(String courtId, ResultCallback<Court> callback) {
        return executor.execute(api.getCourt(courtId), DtoMapper::toCourt, callback);
    }

    @Override
    public Cancellable getCourtUnits(String courtId, ResultCallback<List<CourtUnit>> callback) {
        return executor.execute(api.getCourtUnits(courtId), DtoMapper::toCourtUnits, callback);
    }

    @Override
    public Cancellable getOperatingHours(String courtId, ResultCallback<List<OperatingHour>> callback) {
        return executor.execute(api.getOperatingHours(courtId), DtoMapper::toOperatingHours, callback);
    }
}
