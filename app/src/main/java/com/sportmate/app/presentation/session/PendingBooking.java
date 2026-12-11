package com.sportmate.app.presentation.session;

import android.os.Bundle;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import javax.inject.Inject;
import javax.inject.Singleton;

/**
 * The booking a guest chose before signing in: the summary's navigation arguments (venue, court
 * unit, date and venue-local times). When the guest signs in, {@code MainActivity} reopens the
 * summary with them so the booking can be confirmed. Kept in memory only: it holds no personal data,
 * and a guest who leaves the app simply chooses again.
 */
@Singleton
public final class PendingBooking {
    @Nullable
    private Bundle summaryArgs;

    @Inject
    public PendingBooking() {
    }

    public synchronized void set(@NonNull Bundle args) {
        summaryArgs = new Bundle(args);
    }

    /** The pending summary arguments, or null; taking them clears them. */
    @Nullable
    public synchronized Bundle take() {
        Bundle args = summaryArgs;
        summaryArgs = null;
        return args;
    }

    public synchronized void clear() {
        summaryArgs = null;
    }
}
