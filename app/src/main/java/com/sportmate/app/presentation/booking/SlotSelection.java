package com.sportmate.app.presentation.booking;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.sportmate.app.domain.model.CourtUnitSlots;
import com.sportmate.app.domain.model.Slot;

import java.util.Collections;
import java.util.List;

/**
 * Consecutive free slots of one court unit on the grid, by slot index (both ends included). A booking is
 * one court unit and one unbroken time range, so a selection never spans court units or gaps.
 */
public final class SlotSelection {
    @NonNull
    final String courtUnitId;
    final int from;
    final int to;

    SlotSelection(@NonNull String courtUnitId, int from, int to) {
        this.courtUnitId = courtUnitId;
        this.from = from;
        this.to = to;
    }

    /**
     * The selection after tapping a slot of a court, or null when nothing is left selected.
     * Tapping a taken slot changes nothing. Tapping another court, or a slot that cannot join the
     * current range without crossing a taken slot, starts again from that slot. Tapping an end of
     * the range removes that end; tapping inside it keeps only that slot.
     */
    @Nullable
    static SlotSelection tap(@Nullable SlotSelection current, @NonNull CourtUnitSlots court, int index) {
        List<Slot> slots = court.getSlots();
        if (index < 0 || index >= slots.size() || !slots.get(index).isFree()) {
            return current;
        }
        String id = court.getCourtUnitId();
        if (current == null || !current.courtUnitId.equals(id)) {
            return new SlotSelection(id, index, index);
        }
        if (index >= current.from && index <= current.to) {
            if (current.from == current.to) {
                return null;
            }
            if (index == current.from) {
                return new SlotSelection(id, current.from + 1, current.to);
            }
            if (index == current.to) {
                return new SlotSelection(id, current.from, current.to - 1);
            }
            return new SlotSelection(id, index, index);
        }
        int from = Math.min(current.from, index);
        int to = Math.max(current.to, index);
        for (int i = from; i <= to; i++) {
            if (!slots.get(i).isFree()) {
                return new SlotSelection(id, index, index);
            }
        }
        return new SlotSelection(id, from, to);
    }

    /**
     * The slots of the court unit from {@code startTime} to {@code endTime} (venue-local
     * {@code "HH:mm"}), or null unless that whole range exists and is free.
     */
    @Nullable
    static SlotSelection ofTimes(@NonNull CourtUnitSlots unit, @NonNull String startTime, @NonNull String endTime) {
        List<Slot> slots = unit.getSlots();
        int from = -1;
        for (int i = 0; i < slots.size(); i++) {
            if (from < 0 && slots.get(i).getStartTime().equals(startTime)) {
                from = i;
            }
            if (from >= 0) {
                if (!slots.get(i).isFree()) {
                    return null;
                }
                if (slots.get(i).getEndTime().equals(endTime)) {
                    return new SlotSelection(unit.getCourtUnitId(), from, i);
                }
            }
        }
        return null;
    }

    boolean contains(@NonNull String courtUnitId, int index) {
        return this.courtUnitId.equals(courtUnitId) && index >= from && index <= to;
    }

    /** The selected slots of the court, or an empty list if they are no longer all free. */
    @NonNull
    List<Slot> slotsOf(@NonNull CourtUnitSlots court) {
        List<Slot> slots = court.getSlots();
        if (!court.getCourtUnitId().equals(courtUnitId) || to >= slots.size()) {
            return Collections.emptyList();
        }
        List<Slot> chosen = slots.subList(from, to + 1);
        for (Slot slot : chosen) {
            if (!slot.isFree()) {
                return Collections.emptyList();
            }
        }
        return chosen;
    }

    @NonNull
    public String getCourtUnitId() {
        return courtUnitId;
    }

    public int getFrom() {
        return from;
    }

    public int getTo() {
        return to;
    }
}
