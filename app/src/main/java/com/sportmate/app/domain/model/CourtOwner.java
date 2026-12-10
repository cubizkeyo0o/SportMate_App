package com.sportmate.app.domain.model;

import androidx.annotation.NonNull;

/** A user an Admin can assign as a court's owner (active, CourtOwner role). */
public final class CourtOwner {
    private final String id;
    private final String displayName;
    private final String email;

    public CourtOwner(@NonNull String id, @NonNull String displayName, @NonNull String email) {
        this.id = id;
        this.displayName = displayName;
        this.email = email;
    }

    @NonNull
    public String getId() {
        return id;
    }

    @NonNull
    public String getDisplayName() {
        return displayName;
    }

    @NonNull
    public String getEmail() {
        return email;
    }
}
