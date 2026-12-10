package com.sportmate.app.presentation.common;

import androidx.annotation.DrawableRes;
import androidx.annotation.Nullable;

import com.sportmate.app.R;

/**
 * The icon for a sport, chosen by its stable slug (docs/BUSINESS_RULES.md section 3). A sport without
 * its own icon, such as one added to the catalog later, gets the generic sports icon.
 */
public final class SportIcons {
    private SportIcons() {
    }

    @DrawableRes
    public static int forSlug(@Nullable String slug) {
        if (slug == null) {
            return R.drawable.ic_sports;
        }
        switch (slug) {
            case "tennis":
                return R.drawable.ic_sport_tennis;
            case "badminton":
                return R.drawable.ic_sport_badminton;
            case "basketball":
                return R.drawable.ic_sport_basketball;
            case "football":
                return R.drawable.ic_sport_football;
            case "pickleball":
                return R.drawable.ic_sport_pickleball;
            case "table-tennis":
                return R.drawable.ic_sport_table_tennis;
            case "volleyball":
                return R.drawable.ic_sport_volleyball;
            default:
                return R.drawable.ic_sports;
        }
    }
}
