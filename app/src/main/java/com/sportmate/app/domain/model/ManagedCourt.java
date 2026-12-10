package com.sportmate.app.domain.model;

import androidx.annotation.NonNull;

/** A court as Admin or its CourtOwner manages it: the court's details, any status, and its owner. */
public final class ManagedCourt {
    private final Court court;
    private final String ownerId;

    public ManagedCourt(@NonNull Court court, @NonNull String ownerId) {
        this.court = court;
        this.ownerId = ownerId;
    }

    @NonNull
    public Court getCourt() {
        return court;
    }

    @NonNull
    public String getId() {
        return court.getId();
    }

    /** The assigned CourtOwner's user id. */
    @NonNull
    public String getOwnerId() {
        return ownerId;
    }
}
