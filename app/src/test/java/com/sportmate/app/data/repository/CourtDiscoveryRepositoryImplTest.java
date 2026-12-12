package com.sportmate.app.data.repository;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.sportmate.app.data.remote.api.CourtDiscoveryApi;
import com.sportmate.app.domain.common.AppError;
import com.sportmate.app.domain.model.Court;
import com.sportmate.app.domain.model.CourtAvailability;
import com.sportmate.app.domain.model.CourtMedia;
import com.sportmate.app.domain.model.CourtUnitSlots;
import com.sportmate.app.domain.model.CourtUnit;
import com.sportmate.app.domain.model.CourtStatus;
import com.sportmate.app.domain.model.MediaKind;
import com.sportmate.app.domain.model.OperatingHour;
import com.sportmate.app.domain.model.PricePeriod;
import com.sportmate.app.domain.model.Slot;
import com.sportmate.app.domain.model.SlotStatus;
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

/** api/v1/discovery/courts against the backend's JSON shapes and status codes. */
public class CourtDiscoveryRepositoryImplTest {
    private static final String COURT_ID = "7d4e2a10-5b3c-4f1e-9a8b-0c1d2e3f4a5b";

    private MockWebServer server;
    private CourtDiscoveryRepositoryImpl repository;

    @Before
    public void setUp() throws Exception {
        server = new MockWebServer();
        server.start();
        CourtDiscoveryApi api = TestNetwork.retrofit(server, new FakeTokenStorage("access-1", "refresh-1"))
                .create(CourtDiscoveryApi.class);
        repository = new CourtDiscoveryRepositoryImpl(api, TestNetwork.executor());
    }

    @After
    public void tearDown() throws Exception {
        server.shutdown();
    }

    // --- List ---

    @Test
    public void listMapsSnakeCaseCourtsWithBearerToken() throws Exception {
        server.enqueue(json("[" + court(COURT_ID, "Court A", "\"Indoor, lit\"") + ","
                + court("8e5f3b21-6c4d-4a2f-8b9c-1d2e3f4a5b6c", "Court B", "null") + "]"));

        List<Court> courts = courts().result();

        RecordedRequest request = server.takeRequest();
        assertEquals("GET", request.getMethod());
        assertEquals("/api/v1/discovery/courts", request.getPath());
        assertEquals("Bearer access-1", request.getHeader("Authorization"));
        assertEquals(2, courts.size());
        Court first = courts.get(0);
        assertEquals(COURT_ID, first.getId());
        assertEquals("Court A", first.getName());
        assertEquals("Indoor, lit", first.getDescription());
        assertEquals("12 Tran Hung Dao", first.getAddress());
        assertEquals("Hanoi", first.getCity());
        assertEquals(new BigDecimal("21.028511"), first.getLatitude());
        assertEquals(new BigDecimal("105.804817"), first.getLongitude());
        assertEquals("Asia/Ho_Chi_Minh", first.getTimeZoneId());
        assertEquals(CourtStatus.ACTIVE, first.getStatus());
        assertNull(courts.get(1).getDescription());
    }

    @Test
    public void emptyListIsSuccess() throws Exception {
        server.enqueue(json("[]"));

        assertTrue(courts().result().isEmpty());
    }

    @Test
    public void listFailures() throws Exception {
        server.enqueue(new MockResponse().setResponseCode(401).addHeader("WWW-Authenticate", "Bearer"));
        server.enqueue(problem(400, "{\"title\":\"One or more validation errors occurred.\",\"status\":400,"
                + "\"errors\":{\"x\":[\"Bad.\"]}}"));
        server.enqueue(problem(403, "{\"title\":\"This account is not active.\",\"status\":403}"));
        server.enqueue(new MockResponse().setResponseCode(503));

        assertEquals(AppError.Kind.UNAUTHORIZED, courts().error().getKind());
        assertEquals(AppError.Kind.VALIDATION, courts().error().getKind());
        assertEquals(AppError.Kind.FORBIDDEN, courts().error().getKind());
        assertEquals(AppError.Kind.SERVER, courts().error().getKind());

        server.shutdown();
        assertEquals(AppError.Kind.NETWORK, courts().error().getKind());
    }

    // --- Detail ---

    @Test
    public void detailLoadsCourtById() throws Exception {
        server.enqueue(json(court(COURT_ID, "Court A", "null")));

        BlockingCallback<Court> callback = new BlockingCallback<>();
        repository.getCourt(COURT_ID, callback);
        Court court = callback.await().result();

        RecordedRequest request = server.takeRequest();
        assertEquals("GET", request.getMethod());
        assertEquals("/api/v1/discovery/courts/" + COURT_ID, request.getPath());
        assertEquals("Court A", court.getName());
    }

    @Test
    public void inactiveOrUnknownCourtIsNotFound() throws Exception {
        server.enqueue(problem(404, "{\"title\":\"Court not found.\",\"status\":404}"));

        BlockingCallback<Court> callback = new BlockingCallback<>();
        repository.getCourt(COURT_ID, callback);
        AppError error = callback.await().error();

        assertEquals(AppError.Kind.NOT_FOUND, error.getKind());
        assertEquals("Court not found.", error.getMessage());
    }

    @Test
    public void incompleteCourtIsAnUnreadableResponse() throws Exception {
        server.enqueue(json("{\"id\":\"" + COURT_ID + "\",\"name\":\"Court A\"}"));

        BlockingCallback<Court> callback = new BlockingCallback<>();
        repository.getCourt(COURT_ID, callback);

        assertEquals(AppError.Kind.UNKNOWN, callback.await().error().getKind());
    }

    @Test
    public void listMapsTheSportsOfEachVenuesCourts() throws Exception {
        String withSports = court(COURT_ID, "Venue A", "null").replace("\"status\":\"active\"}",
                "\"status\":\"active\",\"sports\":[{\"id\":\"s-1\",\"name\":\"Badminton\","
                        + "\"slug\":\"badminton\"},{\"id\":\"s-2\",\"name\":\"Tennis\",\"slug\":\"tennis\"}]}");
        server.enqueue(json("[" + withSports + "," + court("8e5f3b21-6c4d-4a2f-8b9c-1d2e3f4a5b6c", "Venue B", "null")
                + "]"));

        List<Court> courts = courts().result();

        assertEquals(2, courts.get(0).getSports().size());
        assertEquals("tennis", courts.get(0).getSports().get(1).getSlug());
        // A response without the list maps to no sports.
        assertTrue(courts.get(1).getSports().isEmpty());
    }

    // --- Court units ---

    @Test
    public void courtUnitsMapNameSportExactPriceAndCurrency() throws Exception {
        server.enqueue(json("[{\"id\":\"cs-1\",\"name\":\"Court 1\",\"sport\":{\"id\":\"s-1\",\"name\":\"Badminton\",\"slug\":\"badminton\"},"
                + "\"price_per_hour\":150000.00,\"currency\":\"VND\",\"is_active\":true},"
                + "{\"id\":\"cs-2\",\"name\":\"Court 2\",\"sport\":{\"id\":\"s-2\",\"name\":\"Tennis\",\"slug\":\"tennis\"},"
                + "\"price_per_hour\":12.75,\"currency\":\"USD\",\"is_active\":true}]"));

        BlockingCallback<List<CourtUnit>> callback = new BlockingCallback<>();
        repository.getCourtUnits(COURT_ID, callback);
        List<CourtUnit> sports = callback.await().result();

        RecordedRequest request = server.takeRequest();
        assertEquals("GET", request.getMethod());
        assertEquals("/api/v1/discovery/courts/" + COURT_ID + "/units", request.getPath());
        assertEquals(2, sports.size());
        assertEquals("cs-1", sports.get(0).getId());
        assertEquals("Court 1", sports.get(0).getName());
        assertEquals("s-1", sports.get(0).getSport().getId());
        assertEquals("Badminton", sports.get(0).getSport().getName());
        assertEquals("badminton", sports.get(0).getSport().getSlug());
        assertEquals(new BigDecimal("150000.00"), sports.get(0).getPricePerHour());
        assertEquals("VND", sports.get(0).getCurrency());
        assertEquals(new BigDecimal("12.75"), sports.get(1).getPricePerHour());
        assertEquals("USD", sports.get(1).getCurrency());
    }

    @Test
    public void venueAndCourtUnitMediaAreMappedInOrderAndUnknownKindsAreLeftOut() throws Exception {
        String venue = court(COURT_ID, "Court A", "null");
        server.enqueue(json("[" + venue.substring(0, venue.length() - 1) + ",\"media\":["
                + "{\"id\":\"m-1\",\"court_unit_id\":null,\"kind\":\"image\",\"url\":\"/api/v1/media/a.jpg\","
                + "\"thumbnail_url\":null,\"caption\":\"Main hall\",\"credit\":null,\"sort_order\":1},"
                + "{\"id\":\"m-2\",\"court_unit_id\":null,\"kind\":\"panorama\",\"url\":\"https://example.com/p\","
                + "\"sort_order\":2},"
                + "{\"id\":\"m-3\",\"court_unit_id\":null,\"kind\":\"video\","
                + "\"url\":\"https://www.youtube.com/watch?v=abcdefghijk\","
                + "\"thumbnail_url\":\"https://img.youtube.com/vi/abcdefghijk/hqdefault.jpg\",\"sort_order\":3}]}]"));

        Court court = courts().result().get(0);

        assertEquals(2, court.getMedia().size());
        CourtMedia photo = court.getMedia().get(0);
        assertEquals("m-1", photo.getId());
        assertNull(photo.getCourtUnitId());
        assertEquals(MediaKind.IMAGE, photo.getKind());
        assertEquals("/api/v1/media/a.jpg", photo.getPreviewUrl());
        assertEquals("Main hall", photo.getCaption());
        CourtMedia video = court.getMedia().get(1);
        assertEquals(MediaKind.VIDEO, video.getKind());
        assertEquals("https://img.youtube.com/vi/abcdefghijk/hqdefault.jpg", video.getPreviewUrl());
        assertEquals("m-1", court.getCover().getId());

        server.enqueue(json("[{\"id\":\"cs-1\",\"name\":\"Court 1\",\"sport\":{\"id\":\"s-1\",\"name\":\"Badminton\","
                + "\"slug\":\"badminton\"},\"price_per_hour\":150000.00,\"currency\":\"VND\",\"media\":["
                + "{\"id\":\"m-9\",\"court_unit_id\":\"cs-1\",\"kind\":\"image\","
                + "\"url\":\"https://images.pexels.com/photos/1/p.jpeg\",\"credit\":\"Pexels\",\"sort_order\":1}]}]"));
        BlockingCallback<List<CourtUnit>> units = new BlockingCallback<>();
        repository.getCourtUnits(COURT_ID, units);
        CourtMedia unitPhoto = units.await().result().get(0).getMedia().get(0);
        assertEquals("cs-1", unitPhoto.getCourtUnitId());
        assertEquals("Pexels", unitPhoto.getCredit());
    }

    @Test
    public void courtsWithoutMediaHaveNoCover() throws Exception {
        server.enqueue(json("[" + court(COURT_ID, "Court A", "null") + "]"));

        Court court = courts().result().get(0);

        assertTrue(court.getMedia().isEmpty());
        assertNull(court.getCover());
    }

    @Test
    public void sportsOfUnknownCourtAreNotFound() throws Exception {
        server.enqueue(problem(404, "{\"title\":\"Court not found.\",\"status\":404}"));

        BlockingCallback<List<CourtUnit>> callback = new BlockingCallback<>();
        repository.getCourtUnits(COURT_ID, callback);

        assertEquals(AppError.Kind.NOT_FOUND, callback.await().error().getKind());
    }

    // --- Operating hours ---

    @Test
    public void operatingHoursKeepLocalTimesAndMapEveryDay() throws Exception {
        StringBuilder body = new StringBuilder("[");
        for (int day = 0; day <= 6; day++) {
            body.append(day == 0 ? "" : ",").append(hour(day, "08:00", "22:00"));
        }
        body.append(",").append(hour(6, "23:00", "23:59")).append("]");
        server.enqueue(json(body.toString()));

        List<OperatingHour> hours = operatingHours().result();

        RecordedRequest request = server.takeRequest();
        assertEquals("GET", request.getMethod());
        assertEquals("/api/v1/discovery/courts/" + COURT_ID + "/operating-hours", request.getPath());
        assertEquals(8, hours.size());
        Weekday[] expected = {Weekday.SUNDAY, Weekday.MONDAY, Weekday.TUESDAY, Weekday.WEDNESDAY,
                Weekday.THURSDAY, Weekday.FRIDAY, Weekday.SATURDAY};
        for (int day = 0; day <= 6; day++) {
            assertEquals(expected[day], hours.get(day).getDay());
            assertEquals("08:00", hours.get(day).getOpensAt());
            assertEquals("22:00", hours.get(day).getClosesAt());
        }
        assertEquals(Weekday.SATURDAY, hours.get(7).getDay());
        assertEquals("23:00", hours.get(7).getOpensAt());
        assertEquals("23:59", hours.get(7).getClosesAt());
    }

    @Test
    public void emptyOperatingHoursIsSuccess() throws Exception {
        server.enqueue(json("[]"));

        assertTrue(operatingHours().result().isEmpty());
    }

    @Test
    public void unknownDayOrMalformedTimeIsAnUnreadableResponse() throws Exception {
        server.enqueue(json("[" + hour(7, "08:00", "22:00") + "]"));
        server.enqueue(json("[" + hour(1, "8:00", "22:00") + "]"));
        server.enqueue(json("[" + hour(1, "08:00", "24:00") + "]"));

        assertEquals(AppError.Kind.UNKNOWN, operatingHours().error().getKind());
        assertEquals(AppError.Kind.UNKNOWN, operatingHours().error().getKind());
        assertEquals(AppError.Kind.UNKNOWN, operatingHours().error().getKind());
    }

    private BlockingCallback<List<Court>> courts() throws InterruptedException {
        BlockingCallback<List<Court>> callback = new BlockingCallback<>();
        repository.getCourts(callback);
        return callback.await();
    }

    private BlockingCallback<List<OperatingHour>> operatingHours() throws InterruptedException {
        BlockingCallback<List<OperatingHour>> callback = new BlockingCallback<>();
        repository.getOperatingHours(COURT_ID, callback);
        return callback.await();
    }

    @Test
    public void sportFilterIsSentAsQuery() throws Exception {
        server.enqueue(json("[" + court(COURT_ID, "Court A", "null") + "]"));

        BlockingCallback<List<Court>> callback = new BlockingCallback<>();
        repository.getCourtsForSport("s-1", callback);

        assertEquals(1, callback.await().result().size());
        assertEquals("/api/v1/discovery/courts?sport_id=s-1", server.takeRequest().getPath());
    }

    @Test
    public void sportsMapTheirPricePeriods() throws Exception {
        server.enqueue(json("[{\"id\":\"cs-1\",\"name\":\"Court 1\",\"sport\":{\"id\":\"s-1\",\"name\":\"Badminton\","
                + "\"slug\":\"badminton\"},\"price_per_hour\":120000.00,\"currency\":\"VND\",\"is_active\":true,"
                + "\"price_periods\":[{\"day_of_week\":2,\"starts_at\":\"17:00\",\"ends_at\":\"21:00\","
                + "\"price_per_hour\":160000.00}]}]"));

        BlockingCallback<List<CourtUnit>> callback = new BlockingCallback<>();
        repository.getCourtUnits(COURT_ID, callback);
        PricePeriod period = callback.await().result().get(0).getPricePeriods().get(0);

        assertEquals(Weekday.TUESDAY, period.getDay());
        assertEquals("17:00", period.getStartsAt());
        assertEquals("21:00", period.getEndsAt());
        assertEquals(new BigDecimal("160000.00"), period.getPricePerHour());
    }

    @Test
    public void availabilityMapsTheVenueItsCourtUnitsAndSlots() throws Exception {
        server.enqueue(json("{\"date\":\"2099-10-05\",\"court\":" + court(COURT_ID, "Venue A", "null") + ","
                + "\"sport\":{\"id\":\"s-1\",\"name\":\"Badminton\","
                + "\"slug\":\"badminton\"},\"slot_minutes\":30,\"units\":[{"
                + "\"court_unit_id\":\"cs-1\",\"name\":\"Court 1\",\"currency\":\"VND\",\"slots\":["
                + slot("10:00", "10:30", "2099-10-05T03:00:00Z", "2099-10-05T03:30:00Z", "free", "120000.00") + ","
                + slot("10:30", "11:00", "2099-10-05T03:30:00Z", "2099-10-05T04:00:00Z", "booked", "120000.00") + ","
                + slot("11:00", "11:30", "2099-10-05T04:00:00Z", "2099-10-05T04:30:00Z", "unavailable", "160000.00")
                + "]}]}"));

        BlockingCallback<CourtAvailability> callback = new BlockingCallback<>();
        repository.getAvailability(COURT_ID, "s-1", "2099-10-05", callback);
        CourtAvailability availability = callback.await().result();

        RecordedRequest request = server.takeRequest();
        assertEquals("/api/v1/discovery/courts/" + COURT_ID + "/availability?sport_id=s-1&date=2099-10-05",
                request.getPath());
        assertEquals(COURT_ID, availability.getCourt().getId());
        assertEquals(30, availability.getSlotMinutes());
        assertEquals("badminton", availability.getSport().getSlug());
        CourtUnitSlots court = availability.getUnits().get(0);
        assertEquals("Court 1", court.getName());
        assertEquals("cs-1", court.getCourtUnitId());
        assertEquals(3, court.getSlots().size());
        Slot first = court.getSlots().get(0);
        assertEquals("10:00", first.getStartTime());
        assertEquals("10:30", first.getEndTime());
        assertEquals(4_094_852_400_000L, first.getStartsAtUtcMillis());
        assertEquals(SlotStatus.FREE, first.getStatus());
        assertEquals(SlotStatus.BOOKED, court.getSlots().get(1).getStatus());
        assertEquals(SlotStatus.UNAVAILABLE, court.getSlots().get(2).getStatus());
        assertEquals(new BigDecimal("160000.00"), court.getSlots().get(2).getPricePerHour());
    }

    private static String slot(String start, String end, String startUtc, String endUtc, String status, String price) {
        return "{\"starts_at\":\"" + start + "\",\"ends_at\":\"" + end + "\",\"starts_at_utc\":\"" + startUtc
                + "\",\"ends_at_utc\":\"" + endUtc + "\",\"status\":\"" + status + "\",\"price_per_hour\":" + price + "}";
    }

    private static String court(String id, String name, String descriptionJson) {
        return "{\"id\":\"" + id + "\",\"name\":\"" + name + "\",\"description\":" + descriptionJson + ","
                + "\"address\":\"12 Tran Hung Dao\",\"city\":\"Hanoi\",\"latitude\":21.028511,"
                + "\"longitude\":105.804817,\"time_zone_id\":\"Asia/Ho_Chi_Minh\",\"status\":\"active\"}";
    }

    private static String hour(int day, String opensAt, String closesAt) {
        return "{\"day_of_week\":" + day + ",\"opens_at\":\"" + opensAt + "\",\"closes_at\":\"" + closesAt + "\"}";
    }

    private static MockResponse json(String body) {
        return new MockResponse().addHeader("Content-Type", "application/json").setBody(body);
    }

    private static MockResponse problem(int code, String body) {
        return new MockResponse()
                .setResponseCode(code)
                .addHeader("Content-Type", "application/problem+json")
                .setBody(body);
    }
}
