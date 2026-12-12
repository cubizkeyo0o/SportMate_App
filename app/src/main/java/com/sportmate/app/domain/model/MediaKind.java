package com.sportmate.app.domain.model;

/** A photo, or a YouTube video that opens outside the app. */
public enum MediaKind {
    IMAGE,
    VIDEO,
    /** A kind this app version does not know; not shown. */
    UNKNOWN
}
