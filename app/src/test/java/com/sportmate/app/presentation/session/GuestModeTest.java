package com.sportmate.app.presentation.session;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.sportmate.app.domain.common.AppError;
import com.sportmate.app.presentation.common.GuestMode;
import com.sportmate.app.testutil.ControllableAuthRepository;

import org.junit.Test;

public class GuestModeTest {
    @Test
    public void onlyAnAuthenticatedSessionIsNotAGuest() {
        assertTrue(GuestMode.isGuest(null));
        assertTrue(GuestMode.isGuest(AuthState.loading()));
        assertTrue(GuestMode.isGuest(AuthState.unauthenticated()));
        assertTrue(GuestMode.isGuest(AuthState.error(AppError.of(AppError.Kind.NETWORK))));
        assertFalse(GuestMode.isGuest(AuthState.authenticated(ControllableAuthRepository.user())));
    }
}
