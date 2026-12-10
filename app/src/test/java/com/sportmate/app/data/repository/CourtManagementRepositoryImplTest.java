package com.sportmate.app.data.repository;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.sportmate.app.data.remote.api.CourtManagementApi;
import com.sportmate.app.domain.common.AppError;
import com.sportmate.app.domain.model.CourtDetails;
import com.sportmate.app.domain.model.CourtOwner;
import com.sportmate.app.domain.model.CourtStatus;
import com.sportmate.app.domain.model.ManagedCourt;
import com.sportmate.app.domain.model.ManagedCourtUnit;
import com.sportmate.app.domain.model.ManagedOperatingHour;
import com.sportmate.app.domain.model.ManagedPricePeriod;
import com.sportmate.app.domain.model.PricePeriod;
import com.sportmate.app.domain.model.Weekday;
import com.sportmate.app.testutil.BlockingCallback;
import com.sportmate.app.testutil.FakeTokenStorage;
import com.sportmate.app.testutil.TestNetwork;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import java.math.BigDecimal;
import java.util.List;

import okhttp3.mockwebserver.MockResponse;
import okhttp3.mockwebserver.MockWebServer;
import okhttp3.mockwebserver.RecordedRequest;

/** Court management endpoints against the backend's JSON shapes and status codes. */
public class CourtManagementRepositoryImplTest {
    private static final String COURT_ID = "7d4e2a10-5b3c-4f1e-9a8b-0c1d2e3f4a5b";
    private static final String OWNER_ID = "4f1c2d7e-8a8b-4d8e-9d52-2b1f0c1a7e11";
    private static final String OTHER_OWNER_ID = "9a8b7c6d-5e4f-4a3b-8c2d-1e0f9a8b7c6d";
    private static final String SPORT_ID = "2b3c4d5e-6f70-4a81-9b2c-3d4e5f607182";
    private static final String UNIT_ID = "8a9b0c1d-2e3f-4a5b-8c6d-7e8f9a0b1c2d";
    private static final String HOUR_ID = "a1b2c3d4-e5f6-4a7b-8c9d-0e1f2a3b4c5d";
    private static final String PERIOD_ID = "b2c3d4e5-f6a7-4b8c-9d0e-1f2a3b4c5d6e";

    private MockWebServer server;
    private CourtManagementRepositoryImpl repository;

    @Before
    public void setUp() throws Exception {
        server = new MockWebServer();
        server.start();
        CourtManagementApi api = TestNetwork.retrofit(server, new FakeTokenStorage("access-1", "refresh-1"))
                .create(CourtManagementApi.class);
        repository = new CourtManagementRepositoryImpl(api, TestNetwork.executor());
    }

    @After
    public void tearDown() throws Exception {
        server.shutdown();
    }

    // --- Courts ---

    @Test
    public void listMapsCourtsWithOwnerAndStatus() throws Exception {
        server.enqueue(json(200, "[" + court("active") + "," + court("inactive").replace(COURT_ID, "c-2") + "]"));

        BlockingCallback<List<ManagedCourt>> callback = new BlockingCallback<>();
        repository.getManagedCourts(callback);
        List<ManagedCourt> courts = callback.await().result();

        RecordedRequest request = server.takeRequest();
        assertEquals("GET", request.getMethod());
        assertEquals("/api/v1/courts", request.getPath());
        assertEquals("Bearer access-1", request.getHeader("Authorization"));
        assertEquals(2, courts.size());
        ManagedCourt first = courts.get(0);
        assertEquals(COURT_ID, first.getId());
        assertEquals(OWNER_ID, first.getOwnerId());
        assertEquals("Court A", first.getCourt().getName());
        assertEquals(new BigDecimal("21.028511"), first.getCourt().getLatitude());
        assertEquals(CourtStatus.ACTIVE, first.getCourt().getStatus());
        assertEquals(CourtStatus.INACTIVE, courts.get(1).getCourt().getStatus());
    }

    @Test
    public void createSendsOwnerAndDetailsButNoStatus() throws Exception {
        server.enqueue(json(201, court("active")));

        BlockingCallback<ManagedCourt> callback = new BlockingCallback<>();
        repository.createCourt(OWNER_ID, details(null), callback);
        callback.await().result();

        RecordedRequest request = server.takeRequest();
        assertEquals("POST", request.getMethod());
        assertEquals("/api/v1/courts", request.getPath());
        JsonObject body = body(request);
        assertEquals(OWNER_ID, body.get("owner_id").getAsString());
        assertEquals("Court A", body.get("name").getAsString());
        assertEquals("12 Tran Hung Dao", body.get("address").getAsString());
        assertEquals("Hanoi", body.get("city").getAsString());
        assertEquals(new BigDecimal("21.028511"), body.get("latitude").getAsBigDecimal());
        assertEquals(new BigDecimal("105.804817"), body.get("longitude").getAsBigDecimal());
        assertEquals("Asia/Ho_Chi_Minh", body.get("time_zone_id").getAsString());
        assertFalse(body.has("status"));
        // A missing description is no description.
        assertFalse(body.has("description"));
    }

    @Test
    public void updateSendsStatusAndKeepsOwnerWhenNoneIsGiven() throws Exception {
        server.enqueue(json(200, court("inactive")));

        BlockingCallback<ManagedCourt> callback = new BlockingCallback<>();
        repository.updateCourt(COURT_ID, details("Indoor"), CourtStatus.INACTIVE, null, callback);
        ManagedCourt court = callback.await().result();

        RecordedRequest request = server.takeRequest();
        assertEquals("PUT", request.getMethod());
        assertEquals("/api/v1/courts/" + COURT_ID, request.getPath());
        JsonObject body = body(request);
        assertEquals("inactive", body.get("status").getAsString());
        assertEquals("Indoor", body.get("description").getAsString());
        assertFalse(body.has("owner_id"));
        assertEquals(CourtStatus.INACTIVE, court.getCourt().getStatus());
    }

    @Test
    public void updateSendsANewOwner() throws Exception {
        server.enqueue(json(200, court("active")));

        BlockingCallback<ManagedCourt> callback = new BlockingCallback<>();
        repository.updateCourt(COURT_ID, details(null), CourtStatus.ACTIVE, OTHER_OWNER_ID, callback);
        callback.await().result();

        JsonObject body = body(server.takeRequest());
        assertEquals(OTHER_OWNER_ID, body.get("owner_id").getAsString());
        assertEquals("active", body.get("status").getAsString());
    }

    @Test
    public void forbiddenAndNotFoundAreReported() throws Exception {
        server.enqueue(problem(403, "{\"title\":\"You do not have permission to manage this court.\",\"status\":403}"));
        server.enqueue(problem(404, "{\"title\":\"Court not found.\",\"status\":404}"));

        BlockingCallback<ManagedCourt> forbidden = new BlockingCallback<>();
        repository.getCourt(COURT_ID, forbidden);
        assertEquals(AppError.Kind.FORBIDDEN, forbidden.await().error().getKind());
        BlockingCallback<ManagedCourt> missing = new BlockingCallback<>();
        repository.getCourt(COURT_ID, missing);
        assertEquals(AppError.Kind.NOT_FOUND, missing.await().error().getKind());
    }

    @Test
    public void ownerValidationErrorsKeepTheirField() throws Exception {
        server.enqueue(problem(400, "{\"title\":\"One or more validation errors occurred.\",\"status\":400,"
                + "\"errors\":{\"owner_id\":[\"Owner must be a user with the CourtOwner role.\"]}}"));

        BlockingCallback<ManagedCourt> callback = new BlockingCallback<>();
        repository.createCourt(OWNER_ID, details(null), callback);
        AppError error = callback.await().error();

        assertEquals(AppError.Kind.VALIDATION, error.getKind());
        assertEquals("Owner must be a user with the CourtOwner role.", error.getFieldErrors().get("owner_id").get(0));
    }

    @Test
    public void courtOwnersAreMapped() throws Exception {
        server.enqueue(json(200, "[{\"id\":\"" + OWNER_ID + "\",\"display_name\":\"Minh\",\"email\":\"minh@example.com\"}]"));

        BlockingCallback<List<CourtOwner>> callback = new BlockingCallback<>();
        repository.getCourtOwners(callback);
        List<CourtOwner> owners = callback.await().result();

        assertEquals("/api/v1/court-owners", server.takeRequest().getPath());
        assertEquals(1, owners.size());
        assertEquals(OWNER_ID, owners.get(0).getId());
        assertEquals("Minh", owners.get(0).getDisplayName());
        assertEquals("minh@example.com", owners.get(0).getEmail());
    }

    // --- Court units ---

    @Test
    public void courtUnitsAreMappedWithBothActiveFlags() throws Exception {
        server.enqueue(json(200, "[" + courtUnit(true, false) + "]"));

        BlockingCallback<List<ManagedCourtUnit>> callback = new BlockingCallback<>();
        repository.getCourtUnits(COURT_ID, callback);
        List<ManagedCourtUnit> sports = callback.await().result();

        assertEquals("/api/v1/courts/" + COURT_ID + "/units", server.takeRequest().getPath());
        ManagedCourtUnit sport = sports.get(0);
        assertEquals(UNIT_ID, sport.getId());
        assertEquals("Court 1", sport.getName());
        assertEquals(SPORT_ID, sport.getSport().getId());
        assertEquals("Badminton", sport.getSport().getName());
        assertTrue(sport.isSportActive());
        assertFalse(sport.isActive());
        assertEquals(new BigDecimal("150000.00"), sport.getPricePerHour());
        assertEquals("VND", sport.getCurrency());
    }

    @Test
    public void addCourtUnitSendsNameSportIdPriceAndCurrency() throws Exception {
        server.enqueue(json(201, courtUnit(true, true)));

        BlockingCallback<ManagedCourtUnit> callback = new BlockingCallback<>();
        repository.addCourtUnit(COURT_ID, "Court 1", SPORT_ID, new BigDecimal("150000.00"), "VND", callback);
        callback.await().result();

        RecordedRequest request = server.takeRequest();
        assertEquals("POST", request.getMethod());
        assertEquals("/api/v1/courts/" + COURT_ID + "/units", request.getPath());
        JsonObject body = body(request);
        assertEquals("Court 1", body.get("name").getAsString());
        assertEquals(SPORT_ID, body.get("sport_id").getAsString());
        assertEquals(new BigDecimal("150000.00"), body.get("price_per_hour").getAsBigDecimal());
        assertEquals("VND", body.get("currency").getAsString());
        assertFalse(body.has("is_active"));
    }

    @Test
    public void aDuplicateCourtNameIsAConflict() throws Exception {
        server.enqueue(problem(409, "{\"title\":\"This venue already has a court with this name.\",\"status\":409}"));

        BlockingCallback<ManagedCourtUnit> callback = new BlockingCallback<>();
        repository.addCourtUnit(COURT_ID, "Court 1", SPORT_ID, BigDecimal.ZERO, "VND", callback);

        assertEquals(AppError.Kind.CONFLICT, callback.await().error().getKind());
    }

    @Test
    public void updateCourtUnitSendsNamePriceCurrencyAndActiveToTheUnitPath() throws Exception {
        server.enqueue(json(200, courtUnit(true, false)));

        BlockingCallback<ManagedCourtUnit> callback = new BlockingCallback<>();
        repository.updateCourtUnit(COURT_ID, UNIT_ID, "Court A", new BigDecimal("99.5"), "USD", false, callback);
        callback.await().result();

        RecordedRequest request = server.takeRequest();
        assertEquals("PUT", request.getMethod());
        assertEquals("/api/v1/courts/" + COURT_ID + "/units/" + UNIT_ID, request.getPath());
        JsonObject body = body(request);
        assertFalse(body.has("sport_id"));
        assertEquals("Court A", body.get("name").getAsString());
        assertEquals(new BigDecimal("99.5"), body.get("price_per_hour").getAsBigDecimal());
        assertEquals("USD", body.get("currency").getAsString());
        assertFalse(body.get("is_active").getAsBoolean());
    }

    @Test
    public void deactivateSportIsADeleteWithNoContent() throws Exception {
        server.enqueue(new MockResponse().setResponseCode(204));

        BlockingCallback<Void> callback = new BlockingCallback<>();
        repository.deactivateCourtUnit(COURT_ID, UNIT_ID, callback);
        assertNull(callback.await().result());

        RecordedRequest request = server.takeRequest();
        assertEquals("DELETE", request.getMethod());
        assertEquals("/api/v1/courts/" + COURT_ID + "/units/" + UNIT_ID, request.getPath());
    }

    // --- Price periods ---

    @Test
    public void pricePeriodsAreListedAddedUpdatedAndDeletedOnTheSportPath() throws Exception {
        String path = "/api/v1/courts/" + COURT_ID + "/units/" + UNIT_ID + "/price-periods";
        server.enqueue(json(200, "[" + pricePeriod(2, "17:00", "21:00", "160000.00") + "]"));
        server.enqueue(json(201, pricePeriod(0, "08:00", "10:30", "90000.00")));
        server.enqueue(json(200, pricePeriod(6, "06:00", "22:00", "180000.00")));
        server.enqueue(new MockResponse().setResponseCode(204));

        BlockingCallback<List<ManagedPricePeriod>> listed = new BlockingCallback<>();
        repository.getPricePeriods(COURT_ID, UNIT_ID, listed);
        ManagedPricePeriod first = listed.await().result().get(0);
        assertEquals(PERIOD_ID, first.getId());
        assertEquals(Weekday.TUESDAY, first.getPeriod().getDay());
        assertEquals("17:00", first.getPeriod().getStartsAt());
        assertEquals("21:00", first.getPeriod().getEndsAt());
        assertEquals(new BigDecimal("160000.00"), first.getPeriod().getPricePerHour());

        BlockingCallback<ManagedPricePeriod> added = new BlockingCallback<>();
        repository.addPricePeriod(COURT_ID, UNIT_ID,
                new PricePeriod(Weekday.SUNDAY, "08:00", "10:30", new BigDecimal("90000")), added);
        assertEquals("10:30", added.await().result().getPeriod().getEndsAt());

        BlockingCallback<ManagedPricePeriod> updated = new BlockingCallback<>();
        repository.updatePricePeriod(COURT_ID, UNIT_ID, PERIOD_ID,
                new PricePeriod(Weekday.SATURDAY, "06:00", "22:00", new BigDecimal("180000")), updated);
        assertEquals(Weekday.SATURDAY, updated.await().result().getPeriod().getDay());

        BlockingCallback<Void> deleted = new BlockingCallback<>();
        repository.deletePricePeriod(COURT_ID, UNIT_ID, PERIOD_ID, deleted);
        assertNull(deleted.await().result());

        RecordedRequest get = server.takeRequest();
        assertEquals("GET", get.getMethod());
        assertEquals(path, get.getPath());
        RecordedRequest post = server.takeRequest();
        assertEquals("POST", post.getMethod());
        assertEquals(path, post.getPath());
        JsonObject body = body(post);
        assertEquals(0, body.get("day_of_week").getAsInt());
        assertEquals("08:00", body.get("starts_at").getAsString());
        assertEquals("10:30", body.get("ends_at").getAsString());
        assertEquals(new BigDecimal("90000"), body.get("price_per_hour").getAsBigDecimal());
        RecordedRequest put = server.takeRequest();
        assertEquals("PUT", put.getMethod());
        assertEquals(path + "/" + PERIOD_ID, put.getPath());
        assertEquals(6, body(put).get("day_of_week").getAsInt());
        RecordedRequest delete = server.takeRequest();
        assertEquals("DELETE", delete.getMethod());
        assertEquals(path + "/" + PERIOD_ID, delete.getPath());
    }

    @Test
    public void overlappingPricePeriodIsAValidationErrorOnStartsAt() throws Exception {
        server.enqueue(problem(400, "{\"title\":\"One or more validation errors occurred.\",\"status\":400,"
                + "\"errors\":{\"starts_at\":[\"The period overlaps 17:00-21:00 on Tuesday.\"]}}"));

        BlockingCallback<ManagedPricePeriod> callback = new BlockingCallback<>();
        repository.addPricePeriod(COURT_ID, UNIT_ID,
                new PricePeriod(Weekday.TUESDAY, "20:00", "22:00", new BigDecimal("1")), callback);
        AppError error = callback.await().error();

        assertEquals(AppError.Kind.VALIDATION, error.getKind());
        assertEquals("The period overlaps 17:00-21:00 on Tuesday.", error.getFieldErrors().get("starts_at").get(0));
    }

    // --- Operating hours ---

    @Test
    public void operatingHoursAreMappedWithIds() throws Exception {
        server.enqueue(json(200, "[" + hour(1, "06:00", "12:00") + "]"));

        BlockingCallback<List<ManagedOperatingHour>> callback = new BlockingCallback<>();
        repository.getOperatingHours(COURT_ID, callback);
        List<ManagedOperatingHour> hours = callback.await().result();

        assertEquals("/api/v1/courts/" + COURT_ID + "/operating-hours", server.takeRequest().getPath());
        ManagedOperatingHour hour = hours.get(0);
        assertEquals(HOUR_ID, hour.getId());
        assertEquals(Weekday.MONDAY, hour.getDay());
        assertEquals("06:00", hour.getOpensAt());
        assertEquals("12:00", hour.getClosesAt());
    }

    @Test
    public void addHourSendsBackendDayNumber() throws Exception {
        server.enqueue(json(201, hour(0, "14:00", "22:00")));

        BlockingCallback<ManagedOperatingHour> callback = new BlockingCallback<>();
        repository.addOperatingHour(COURT_ID, Weekday.SUNDAY, "14:00", "22:00", callback);
        callback.await().result();

        RecordedRequest request = server.takeRequest();
        assertEquals("POST", request.getMethod());
        JsonObject body = body(request);
        assertEquals(0, body.get("day_of_week").getAsInt());
        assertEquals("14:00", body.get("opens_at").getAsString());
        assertEquals("22:00", body.get("closes_at").getAsString());
    }

    @Test
    public void updateAndDeleteHourUseTheHourPath() throws Exception {
        server.enqueue(json(200, hour(6, "08:00", "10:00")));
        server.enqueue(new MockResponse().setResponseCode(204));

        BlockingCallback<ManagedOperatingHour> updated = new BlockingCallback<>();
        repository.updateOperatingHour(COURT_ID, HOUR_ID, Weekday.SATURDAY, "08:00", "10:00", updated);
        assertEquals(Weekday.SATURDAY, updated.await().result().getDay());
        BlockingCallback<Void> deleted = new BlockingCallback<>();
        repository.deleteOperatingHour(COURT_ID, HOUR_ID, deleted);
        deleted.await().result();

        RecordedRequest put = server.takeRequest();
        assertEquals("PUT", put.getMethod());
        assertEquals("/api/v1/courts/" + COURT_ID + "/operating-hours/" + HOUR_ID, put.getPath());
        assertEquals(6, body(put).get("day_of_week").getAsInt());
        RecordedRequest delete = server.takeRequest();
        assertEquals("DELETE", delete.getMethod());
        assertEquals("/api/v1/courts/" + COURT_ID + "/operating-hours/" + HOUR_ID, delete.getPath());
    }

    @Test
    public void overlappingPeriodIsAConflict() throws Exception {
        server.enqueue(problem(409, "{\"title\":\"The period overlaps 06:00-12:00 on Monday.\",\"status\":409}"));

        BlockingCallback<ManagedOperatingHour> callback = new BlockingCallback<>();
        repository.addOperatingHour(COURT_ID, Weekday.MONDAY, "11:00", "13:00", callback);
        AppError error = callback.await().error();

        assertEquals(AppError.Kind.CONFLICT, error.getKind());
        assertEquals("The period overlaps 06:00-12:00 on Monday.", error.getMessage());
    }

    @Test
    public void unreadableHourIsUnknown() throws Exception {
        server.enqueue(json(200, "[" + hour(1, "6am", "12:00") + "]"));

        BlockingCallback<List<ManagedOperatingHour>> callback = new BlockingCallback<>();
        repository.getOperatingHours(COURT_ID, callback);

        assertEquals(AppError.Kind.UNKNOWN, callback.await().error().getKind());
    }

    // --- JSON ---

    private static CourtDetails details(String description) {
        return new CourtDetails("Court A", description, "12 Tran Hung Dao", "Hanoi",
                new BigDecimal("21.028511"), new BigDecimal("105.804817"), "Asia/Ho_Chi_Minh");
    }

    private static String court(String status) {
        return "{\"id\":\"" + COURT_ID + "\",\"owner_id\":\"" + OWNER_ID + "\",\"name\":\"Court A\","
                + "\"description\":null,\"address\":\"12 Tran Hung Dao\",\"city\":\"Hanoi\","
                + "\"latitude\":21.028511,\"longitude\":105.804817,\"time_zone_id\":\"Asia/Ho_Chi_Minh\","
                + "\"status\":\"" + status + "\",\"created_at_utc\":\"2026-10-01T03:00:00Z\","
                + "\"updated_at_utc\":\"2026-10-01T03:00:00Z\"}";
    }

    private static String courtUnit(boolean sportActive, boolean active) {
        return "{\"id\":\"" + UNIT_ID + "\",\"name\":\"Court 1\",\"sport\":{\"id\":\"" + SPORT_ID + "\",\"name\":\"Badminton\",\"slug\":\"badminton\","
                + "\"is_active\":" + sportActive + "},\"price_per_hour\":150000.00,\"currency\":\"VND\","
                + "\"is_active\":" + active + ",\"created_at_utc\":\"2026-10-01T03:00:00Z\","
                + "\"updated_at_utc\":\"2026-10-01T03:00:00Z\"}";
    }

    private static String pricePeriod(int day, String startsAt, String endsAt, String price) {
        return "{\"id\":\"" + PERIOD_ID + "\",\"day_of_week\":" + day + ",\"starts_at\":\"" + startsAt + "\","
                + "\"ends_at\":\"" + endsAt + "\",\"price_per_hour\":" + price + ","
                + "\"created_at_utc\":\"2026-10-01T03:00:00Z\",\"updated_at_utc\":\"2026-10-01T03:00:00Z\"}";
    }

    private static String hour(int day, String opensAt, String closesAt) {
        return "{\"id\":\"" + HOUR_ID + "\",\"day_of_week\":" + day + ",\"opens_at\":\"" + opensAt + "\","
                + "\"closes_at\":\"" + closesAt + "\",\"created_at_utc\":\"2026-10-01T03:00:00Z\","
                + "\"updated_at_utc\":\"2026-10-01T03:00:00Z\"}";
    }

    private static JsonObject body(RecordedRequest request) {
        return JsonParser.parseString(request.getBody().readUtf8()).getAsJsonObject();
    }

    private static MockResponse json(int code, String body) {
        return new MockResponse().setResponseCode(code).addHeader("Content-Type", "application/json").setBody(body);
    }

    private static MockResponse problem(int code, String body) {
        return new MockResponse()
                .setResponseCode(code)
                .addHeader("Content-Type", "application/problem+json")
                .setBody(body);
    }
}
