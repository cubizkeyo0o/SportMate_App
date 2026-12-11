package com.sportmate.app.domain.repository;

import com.sportmate.app.domain.common.Cancellable;
import com.sportmate.app.domain.common.ResultCallback;
import com.sportmate.app.domain.model.Booking;
import com.sportmate.app.domain.model.NewBooking;

import java.util.List;

/**
 * Bookings: the signed-in user's own, and for Admin or a CourtOwner the bookings of courts they
 * manage. The backend decides availability, price and every status change;
 * a booking the caller may not see is reported as NOT_FOUND.
 */
public interface BookingRepository {
    /**
     * Creates a Pending booking for a court-sport link (from court discovery) between two instants.
     * CONFLICT means the court is already booked for part of that time.
     */
    Cancellable createBooking(
            String courtUnitId,
            long startsAtUtcMillis,
            long endsAtUtcMillis,
            ResultCallback<Booking> callback);

    /**
     * Creates several Pending bookings of one venue at once, all or nothing. CONFLICT means one of
     * them is already booked for part of its time, and none was created.
     */
    Cancellable createBookings(List<NewBooking> requested, ResultCallback<List<Booking>> callback);

    Cancellable getBooking(String bookingId, ResultCallback<Booking> callback);

    /** Ordered by start time. */
    Cancellable getMyBookings(ResultCallback<List<Booking>> callback);

    /** Mock payment: a Pending booking becomes Confirmed if its hold is still running. */
    Cancellable pay(String bookingId, ResultCallback<Booking> callback);

    /** Cancels a Pending or Confirmed booking before it starts. */
    Cancellable cancel(String bookingId, ResultCallback<Booking> callback);

    /** Every booking of a court the caller manages, ordered by start time. */
    Cancellable getCourtBookings(String courtId, ResultCallback<List<Booking>> callback);

    /** Marks a Confirmed booking Completed after it ended. The court's CourtOwner or Admin. */
    Cancellable complete(String bookingId, ResultCallback<Booking> callback);

    /** Marks a Confirmed booking NoShow after it ended. The court's CourtOwner or Admin. */
    Cancellable markNoShow(String bookingId, ResultCallback<Booking> callback);
}
