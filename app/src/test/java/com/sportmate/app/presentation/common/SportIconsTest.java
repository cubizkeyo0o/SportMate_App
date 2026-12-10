package com.sportmate.app.presentation.common;

import static org.junit.Assert.assertEquals;

import com.sportmate.app.R;

import org.junit.Test;

public class SportIconsTest {
    @Test
    public void everySeededSportHasItsOwnIcon() {
        assertEquals(R.drawable.ic_sport_tennis, SportIcons.forSlug("tennis"));
        assertEquals(R.drawable.ic_sport_badminton, SportIcons.forSlug("badminton"));
        assertEquals(R.drawable.ic_sport_basketball, SportIcons.forSlug("basketball"));
        assertEquals(R.drawable.ic_sport_football, SportIcons.forSlug("football"));
        assertEquals(R.drawable.ic_sport_pickleball, SportIcons.forSlug("pickleball"));
        assertEquals(R.drawable.ic_sport_table_tennis, SportIcons.forSlug("table-tennis"));
        assertEquals(R.drawable.ic_sport_volleyball, SportIcons.forSlug("volleyball"));
    }

    @Test
    public void unknownOrMissingSportFallsBackToGenericIcon() {
        assertEquals(R.drawable.ic_sports, SportIcons.forSlug("curling"));
        assertEquals(R.drawable.ic_sports, SportIcons.forSlug("Tennis"));
        assertEquals(R.drawable.ic_sports, SportIcons.forSlug(null));
    }
}
