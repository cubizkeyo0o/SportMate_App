package com.sportmate.app.presentation.common;

import androidx.annotation.Nullable;

import com.sportmate.app.presentation.session.AuthState;

/**
 * Whether the app is used without signing in. Guests browse courts and play requests (the screens
 * of the auth flow); every action that needs an account sends them to sign in instead.
 */
public final class GuestMode {
    private GuestMode() {
    }

    public static boolean isGuest(@Nullable AuthState state) {
        return state == null || state.getStatus() != AuthState.Status.AUTHENTICATED;
    }
}
