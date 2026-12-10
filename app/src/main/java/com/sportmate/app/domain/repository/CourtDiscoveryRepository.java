package com.sportmate.app.domain.repository;

import com.sportmate.app.domain.common.Cancellable;
import com.sportmate.app.domain.common.ResultCallback;
import com.sportmate.app.domain.model.Court;
import com.sportmate.app.domain.model.CourtAvailability;
import com.sportmate.app.domain.model.CourtUnit;
import com.sportmate.app.domain.model.OperatingHour;

import java.util.List;

/**
 * Courts any signed-in user can browse. Only active courts exist here; a court that is inactive or
 * unknown is reported as NOT_FOUND.
 */
public interface CourtDiscoveryRepository {
    /** Ordered by name. */
    Cancellable getCourts(ResultCallback<List<Court>> callback);

    /** Venues with an active court unit of the sport (by sport id), ordered by name. */
    Cancellable getCourtsForSport(String sportId, ResultCallback<List<Court>> callback);

    /**
     * The 30-minute slot grid of one venue on one court-local date ({@code "yyyy-MM-dd"}): one row per
     * active court unit of the sport.
     */
    Cancellable getAvailability(
            String courtId, String sportId, String date, ResultCallback<CourtAvailability> callback);

    Cancellable getCourt(String courtId, ResultCallback<Court> callback);

    /** The venue's active court units, ordered by name. */
    Cancellable getCourtUnits(String courtId, ResultCallback<List<CourtUnit>> callback);

    /** Weekly periods, ordered by day (Sunday first) then opening time. */
    Cancellable getOperatingHours(String courtId, ResultCallback<List<OperatingHour>> callback);
}
