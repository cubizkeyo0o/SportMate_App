package com.sportmate.app.presentation.management;

import androidx.annotation.Nullable;

import com.sportmate.app.domain.model.User;
import com.sportmate.app.domain.model.UserRole;
import com.sportmate.app.presentation.session.AuthState;
import com.sportmate.app.presentation.session.SessionManager;

/**
 * Which management screens to offer, from the signed-in user's role. Only decides what the app
 * shows: the backend checks the role and court ownership on every request.
 */
public final class ManagementAccess {
    private ManagementAccess() {
    }

    /** Admin and CourtOwner can open court management. */
    public static boolean canManageCourts(@Nullable User user) {
        return user != null && (user.getRole() == UserRole.ADMIN || user.getRole() == UserRole.COURT_OWNER);
    }

    /** Only an Admin creates courts and assigns their owners. */
    public static boolean isAdmin(@Nullable User user) {
        return user != null && user.getRole() == UserRole.ADMIN;
    }

    @Nullable
    static User currentUser(SessionManager sessionManager) {
        AuthState state = sessionManager.getAuthState().getValue();
        return state == null ? null : state.getUser();
    }
}
