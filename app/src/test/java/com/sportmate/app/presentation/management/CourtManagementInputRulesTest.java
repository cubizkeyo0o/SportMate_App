package com.sportmate.app.presentation.management;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.sportmate.app.R;
import com.sportmate.app.domain.model.CourtDetails;
import com.sportmate.app.presentation.common.UiText;

import org.junit.Test;

import java.math.BigDecimal;
import java.util.Map;

public class CourtManagementInputRulesTest {
    private static final String LONG_151 = repeat('a', 151);

    @Test
    public void validCourtHasNoErrors() {
        assertTrue(validate("Court A", "", "12 Tran Hung Dao", "Hanoi", "21.028511", "-105.8", "Asia/Ho_Chi_Minh").isEmpty());
    }

    @Test
    public void requiredFieldsAndLengthsMirrorTheBackend() {
        Map<String, UiText> errors = validate(" ", repeat('d', 1001), "", "", "", "", "");

        assertEquals(UiText.of(R.string.manage_error_name_required), errors.get(CourtManagementInputRules.FIELD_NAME));
        assertEquals(UiText.of(R.string.manage_error_description_too_long), errors.get(CourtManagementInputRules.FIELD_DESCRIPTION));
        assertEquals(UiText.of(R.string.manage_error_address_required), errors.get(CourtManagementInputRules.FIELD_ADDRESS));
        assertEquals(UiText.of(R.string.manage_error_city_required), errors.get(CourtManagementInputRules.FIELD_CITY));
        assertEquals(UiText.of(R.string.manage_error_latitude), errors.get(CourtManagementInputRules.FIELD_LATITUDE));
        assertEquals(UiText.of(R.string.manage_error_longitude), errors.get(CourtManagementInputRules.FIELD_LONGITUDE));
        assertEquals(UiText.of(R.string.manage_error_time_zone_required), errors.get(CourtManagementInputRules.FIELD_TIME_ZONE));

        assertEquals(UiText.of(R.string.manage_error_name_too_long),
                validate(LONG_151, "", "a", "b", "0", "0", "UTC").get(CourtManagementInputRules.FIELD_NAME));
    }

    @Test
    public void courtUnitNameIsRequiredAndAtMost100Characters() {
        assertNull(CourtManagementInputRules.courtUnitName(" Court 1 "));
        assertEquals(UiText.of(R.string.manage_error_unit_name_required), CourtManagementInputRules.courtUnitName("  "));
        assertEquals(UiText.of(R.string.manage_error_unit_name_required), CourtManagementInputRules.courtUnitName(null));
        assertNull(CourtManagementInputRules.courtUnitName(repeat('n', 100)));
        assertEquals(UiText.of(R.string.manage_error_unit_name_too_long),
                CourtManagementInputRules.courtUnitName(repeat('n', 101)));
    }

    @Test
    public void coordinatesMustBeInRangeWithAtMostSixDecimals() {
        assertTrue(validate("A", "", "a", "b", "90", "-180", "UTC").isEmpty());
        assertTrue(validate("A", "", "a", "b", "21.1234560", "105.1", "UTC").isEmpty());
        Map<String, UiText> errors = validate("A", "", "a", "b", "90.000001", "105.1234567", "UTC");
        assertNotNull(errors.get(CourtManagementInputRules.FIELD_LATITUDE));
        assertNotNull(errors.get(CourtManagementInputRules.FIELD_LONGITUDE));
        assertNotNull(validate("A", "", "a", "b", "north", "0", "UTC").get(CourtManagementInputRules.FIELD_LATITUDE));
    }

    @Test
    public void detailsAreTrimmedAndBlankDescriptionIsNone() {
        CourtDetails details = CourtManagementInputRules.toDetails(
                " Court A ", "  ", " 12 Tran Hung Dao ", " Hanoi ", " 21.5 ", "105.8", " Asia/Ho_Chi_Minh ");

        assertEquals("Court A", details.getName());
        assertNull(details.getDescription());
        assertEquals("12 Tran Hung Dao", details.getAddress());
        assertEquals("Hanoi", details.getCity());
        assertEquals(new BigDecimal("21.5"), details.getLatitude());
        assertEquals("Asia/Ho_Chi_Minh", details.getTimeZoneId());
    }

    @Test
    public void priceIsZeroOrMoreWithAtMostTwoDecimals() {
        assertNull(CourtManagementInputRules.price("0"));
        assertNull(CourtManagementInputRules.price("150000"));
        assertNull(CourtManagementInputRules.price("99.50"));
        assertNull(CourtManagementInputRules.price("99999999.99"));
        assertNotNull(CourtManagementInputRules.price("-1"));
        assertNotNull(CourtManagementInputRules.price("1.005"));
        assertNotNull(CourtManagementInputRules.price("100000000"));
        assertNotNull(CourtManagementInputRules.price(""));
        assertNotNull(CourtManagementInputRules.price("free"));
    }

    @Test
    public void currencyIsThreeLettersAndNormalizedToUppercase() {
        assertNull(CourtManagementInputRules.currency("vnd"));
        assertNotNull(CourtManagementInputRules.currency("VN"));
        assertNotNull(CourtManagementInputRules.currency("V1D"));
        assertEquals("VND", CourtManagementInputRules.normalizeCurrency(" vnd "));
    }

    @Test
    public void periodNeedsHhMmTimesAndClosesAfterOpens() {
        assertTrue(CourtManagementInputRules.validatePeriod("06:00", "12:00").isEmpty());
        assertTrue(CourtManagementInputRules.validatePeriod("00:00", "23:30").isEmpty());
        assertTrue(CourtManagementInputRules.validatePeriod("06:30", "21:30").isEmpty());

        // Bookings are 30-minute slots: times must be on the hour or half hour.
        Map<String, UiText> offSlot = CourtManagementInputRules.validatePeriod("06:15", "23:59");
        assertEquals(UiText.of(R.string.manage_error_time_half_hour), offSlot.get(CourtManagementInputRules.FIELD_OPENS_AT));
        assertEquals(UiText.of(R.string.manage_error_time_half_hour), offSlot.get(CourtManagementInputRules.FIELD_CLOSES_AT));

        Map<String, UiText> badFormat = CourtManagementInputRules.validatePeriod("6:00", "24:00");
        assertEquals(UiText.of(R.string.manage_error_time_format), badFormat.get(CourtManagementInputRules.FIELD_OPENS_AT));
        assertEquals(UiText.of(R.string.manage_error_time_format), badFormat.get(CourtManagementInputRules.FIELD_CLOSES_AT));

        assertEquals(UiText.of(R.string.manage_error_closes_after_opens),
                CourtManagementInputRules.validatePeriod("12:00", "12:00").get(CourtManagementInputRules.FIELD_CLOSES_AT));
        assertEquals(UiText.of(R.string.manage_error_closes_after_opens),
                CourtManagementInputRules.validatePeriod("22:00", "06:00").get(CourtManagementInputRules.FIELD_CLOSES_AT));
    }

    @Test
    public void pricePeriodNeedsSlotTimesInOrderAndAPrice() {
        assertTrue(CourtManagementInputRules.validatePricePeriod("17:00", "21:30", "160000").isEmpty());

        Map<String, UiText> errors = CourtManagementInputRules.validatePricePeriod("17:10", "17:00", "-1");
        assertEquals(UiText.of(R.string.manage_error_time_half_hour), errors.get(CourtManagementInputRules.FIELD_STARTS_AT));
        assertEquals(UiText.of(R.string.manage_error_price), errors.get(CourtManagementInputRules.FIELD_PRICE));
        // With an invalid start the order is not checked.
        assertEquals(null, errors.get(CourtManagementInputRules.FIELD_ENDS_AT));

        assertEquals(UiText.of(R.string.manage_error_ends_after_starts),
                CourtManagementInputRules.validatePricePeriod("21:00", "17:00", "1")
                        .get(CourtManagementInputRules.FIELD_ENDS_AT));
        assertEquals(UiText.of(R.string.manage_error_time_format),
                CourtManagementInputRules.validatePricePeriod("", "17:00", "1")
                        .get(CourtManagementInputRules.FIELD_STARTS_AT));
        assertEquals(UiText.of(R.string.manage_error_price),
                CourtManagementInputRules.validatePricePeriod("08:00", "09:00", "1.001")
                        .get(CourtManagementInputRules.FIELD_PRICE));
    }

    private static Map<String, UiText> validate(String name, String description, String address, String city,
            String latitude, String longitude, String timeZone) {
        return CourtManagementInputRules.validateCourt(name, description, address, city, latitude, longitude, timeZone);
    }

    private static String repeat(char c, int count) {
        StringBuilder builder = new StringBuilder(count);
        for (int i = 0; i < count; i++) {
            builder.append(c);
        }
        return builder.toString();
    }
}
