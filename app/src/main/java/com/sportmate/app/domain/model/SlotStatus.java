package com.sportmate.app.domain.model;

/** State of one 30-minute slot in the booking grid. */
public enum SlotStatus {
    /** Can be booked. */
    FREE,
    /** Taken by a confirmed booking or a running hold. */
    BOOKED,
    /** Outside operating hours, or already started. */
    UNAVAILABLE,
    /** A value this app version does not know; treated like UNAVAILABLE. */
    UNKNOWN
}
