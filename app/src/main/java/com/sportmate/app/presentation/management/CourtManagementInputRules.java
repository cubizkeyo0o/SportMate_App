package com.sportmate.app.presentation.management;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.sportmate.app.R;
import com.sportmate.app.domain.model.CourtDetails;
import com.sportmate.app.presentation.common.UiText;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Immediate client-side checks for court management forms, mirroring the backend's CourtInputRules,
 * CourtUnitInputRules, CourtOperatingHourInputRules and the price-period rules. The backend stays authoritative (for
 * example, it alone decides whether a time zone exists or two periods overlap). The limits also
 * appear in the error strings; keep them in sync. Field keys are the backend's snake_case request
 * field names, so client and backend validation errors land on the same inputs.
 */
public final class CourtManagementInputRules {
    public static final String FIELD_OWNER = "owner_id";
    public static final String FIELD_NAME = "name";
    public static final String FIELD_DESCRIPTION = "description";
    public static final String FIELD_ADDRESS = "address";
    public static final String FIELD_CITY = "city";
    public static final String FIELD_LATITUDE = "latitude";
    public static final String FIELD_LONGITUDE = "longitude";
    public static final String FIELD_TIME_ZONE = "time_zone_id";
    public static final String FIELD_PRICE = "price_per_hour";
    public static final String FIELD_CURRENCY = "currency";
    public static final String FIELD_OPENS_AT = "opens_at";
    public static final String FIELD_CLOSES_AT = "closes_at";
    public static final String FIELD_STARTS_AT = "starts_at";
    public static final String FIELD_ENDS_AT = "ends_at";

    static final int NAME_MAX_LENGTH = 150;
    static final int COURT_UNIT_NAME_MAX_LENGTH = 100;
    static final int DESCRIPTION_MAX_LENGTH = 1000;
    static final int ADDRESS_MAX_LENGTH = 300;
    static final int CITY_MAX_LENGTH = 100;
    static final int TIME_ZONE_MAX_LENGTH = 64;
    static final int COORDINATE_MAX_DECIMALS = 6;
    static final int PRICE_MAX_DECIMALS = 2;
    static final BigDecimal PRICE_MAX = new BigDecimal("99999999.99");

    private static final Pattern CURRENCY = Pattern.compile("^[A-Za-z]{3}$");
    private static final Pattern LOCAL_TIME = Pattern.compile("^([01][0-9]|2[0-3]):[0-5][0-9]$");
    /** Bookings are 30-minute slots, so hours and price periods start and end on :00 or :30. */
    private static final Pattern SLOT_TIME = Pattern.compile("^([01][0-9]|2[0-3]):(00|30)$");

    private CourtManagementInputRules() {
    }

    /** Errors for the court details form, keyed by field; empty when everything looks valid. */
    @NonNull
    public static Map<String, UiText> validateCourt(
            @Nullable String name,
            @Nullable String description,
            @Nullable String address,
            @Nullable String city,
            @Nullable String latitude,
            @Nullable String longitude,
            @Nullable String timeZoneId) {
        Map<String, UiText> errors = new LinkedHashMap<>();
        putIfInvalid(errors, FIELD_NAME, required(name, NAME_MAX_LENGTH,
                R.string.manage_error_name_required, R.string.manage_error_name_too_long));
        if (trim(description).length() > DESCRIPTION_MAX_LENGTH) {
            errors.put(FIELD_DESCRIPTION, UiText.of(R.string.manage_error_description_too_long));
        }
        putIfInvalid(errors, FIELD_ADDRESS, required(address, ADDRESS_MAX_LENGTH,
                R.string.manage_error_address_required, R.string.manage_error_address_too_long));
        putIfInvalid(errors, FIELD_CITY, required(city, CITY_MAX_LENGTH,
                R.string.manage_error_city_required, R.string.manage_error_city_too_long));
        putIfInvalid(errors, FIELD_LATITUDE, coordinate(latitude, 90, R.string.manage_error_latitude));
        putIfInvalid(errors, FIELD_LONGITUDE, coordinate(longitude, 180, R.string.manage_error_longitude));
        putIfInvalid(errors, FIELD_TIME_ZONE, required(timeZoneId, TIME_ZONE_MAX_LENGTH,
                R.string.manage_error_time_zone_required, R.string.manage_error_time_zone_too_long));
        return errors;
    }

    /** The normalized details; call only after {@link #validateCourt} found no errors. */
    @NonNull
    public static CourtDetails toDetails(
            String name,
            String description,
            String address,
            String city,
            String latitude,
            String longitude,
            String timeZoneId) {
        String trimmedDescription = trim(description);
        return new CourtDetails(
                trim(name),
                trimmedDescription.isEmpty() ? null : trimmedDescription,
                trim(address),
                trim(city),
                new BigDecimal(trim(latitude)),
                new BigDecimal(trim(longitude)),
                trim(timeZoneId));
    }

    /** A court unit's name, such as "Court 1": required, at most 100 characters once trimmed. */
    @Nullable
    public static UiText courtUnitName(@Nullable String value) {
        return required(value, COURT_UNIT_NAME_MAX_LENGTH,
                R.string.manage_error_unit_name_required, R.string.manage_error_unit_name_too_long);
    }

    /** An hourly price: zero or more, at most 2 decimals. */
    @Nullable
    public static UiText price(@Nullable String value) {
        BigDecimal price = parse(value);
        if (price == null) {
            return UiText.of(R.string.manage_error_price);
        }
        if (price.signum() < 0 || price.compareTo(PRICE_MAX) > 0 || price.stripTrailingZeros().scale() > PRICE_MAX_DECIMALS) {
            return UiText.of(R.string.manage_error_price);
        }
        return null;
    }

    /** A 3-letter ISO 4217 code; the backend stores it uppercase. */
    @Nullable
    public static UiText currency(@Nullable String value) {
        return CURRENCY.matcher(trim(value)).matches() ? null : UiText.of(R.string.manage_error_currency);
    }

    @NonNull
    public static String normalizeCurrency(@Nullable String value) {
        return trim(value).toUpperCase(java.util.Locale.ROOT);
    }

    /**
     * Errors for an operating period in court-local {@code "HH:mm"}, on the hour or half hour;
     * empty when it looks valid.
     */
    @NonNull
    public static Map<String, UiText> validatePeriod(@Nullable String opensAt, @Nullable String closesAt) {
        Map<String, UiText> errors = new LinkedHashMap<>();
        timeRange(errors, opensAt, closesAt, FIELD_OPENS_AT, FIELD_CLOSES_AT, R.string.manage_error_closes_after_opens);
        return errors;
    }

    /**
     * Errors for a price period: court-local start and end on the hour or half hour, start before
     * end, and an hourly price. Empty when it looks valid.
     */
    @NonNull
    public static Map<String, UiText> validatePricePeriod(
            @Nullable String startsAt,
            @Nullable String endsAt,
            @Nullable String pricePerHour) {
        Map<String, UiText> errors = new LinkedHashMap<>();
        timeRange(errors, startsAt, endsAt, FIELD_STARTS_AT, FIELD_ENDS_AT, R.string.manage_error_ends_after_starts);
        putIfInvalid(errors, FIELD_PRICE, price(pricePerHour));
        return errors;
    }

    private static void timeRange(
            Map<String, UiText> errors,
            @Nullable String start,
            @Nullable String end,
            String startField,
            String endField,
            int orderMessage) {
        boolean startValid = putIfInvalid(errors, startField, slotTime(start));
        boolean endValid = putIfInvalid(errors, endField, slotTime(end));
        // "HH:mm" strings compare in time order.
        if (startValid && endValid && trim(start).compareTo(trim(end)) >= 0) {
            errors.put(endField, UiText.of(orderMessage));
        }
    }

    @Nullable
    private static UiText slotTime(@Nullable String value) {
        String trimmed = trim(value);
        if (!LOCAL_TIME.matcher(trimmed).matches()) {
            return UiText.of(R.string.manage_error_time_format);
        }
        return SLOT_TIME.matcher(trimmed).matches() ? null : UiText.of(R.string.manage_error_time_half_hour);
    }

    @NonNull
    static String trim(@Nullable String value) {
        return value == null ? "" : value.trim();
    }

    @Nullable
    static BigDecimal parse(@Nullable String value) {
        String trimmed = trim(value);
        if (trimmed.isEmpty()) {
            return null;
        }
        try {
            return new BigDecimal(trimmed);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    @Nullable
    private static UiText required(@Nullable String value, int maxLength, int requiredMessage, int tooLongMessage) {
        String trimmed = trim(value);
        if (trimmed.isEmpty()) {
            return UiText.of(requiredMessage);
        }
        return trimmed.length() > maxLength ? UiText.of(tooLongMessage) : null;
    }

    @Nullable
    private static UiText coordinate(@Nullable String value, int limit, int message) {
        BigDecimal number = parse(value);
        if (number == null
                || number.compareTo(BigDecimal.valueOf(limit)) > 0
                || number.compareTo(BigDecimal.valueOf(-limit)) < 0
                || number.stripTrailingZeros().scale() > COORDINATE_MAX_DECIMALS) {
            return UiText.of(message);
        }
        return null;
    }

    /** @return whether the value was valid (no error was put) */
    private static boolean putIfInvalid(Map<String, UiText> errors, String field, @Nullable UiText error) {
        if (error != null) {
            errors.put(field, error);
        }
        return error == null;
    }
}
