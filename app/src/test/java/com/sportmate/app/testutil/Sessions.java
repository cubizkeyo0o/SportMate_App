package com.sportmate.app.testutil;

import com.sportmate.app.domain.model.User;
import com.sportmate.app.domain.model.UserRole;
import com.sportmate.app.domain.model.UserStatus;
import com.sportmate.app.presentation.session.SessionManager;

/** A SessionManager signed in through its normal restore path, as a user with the given role. */
public final class Sessions {
    private Sessions() {
    }

    public static SessionManager signedInAs(UserRole role) {
        ControllableAuthRepository auth = new ControllableAuthRepository();
        SessionManager sessionManager = new SessionManager(auth);
        auth.storedSession = true;
        sessionManager.restoreIfNeeded();
        auth.restoreCallback.onSuccess(new User("u-1", "alex@example.com", "Alex", null, UserStatus.ACTIVE, role));
        return sessionManager;
    }
}
