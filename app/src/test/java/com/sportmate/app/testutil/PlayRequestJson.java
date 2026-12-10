package com.sportmate.app.testutil;

/**
 * Backend PlayRequestResponse JSON for tests: snake_case properties and snake_case enum values.
 * Coordinates and the participant list are returned to the host only.
 */
public final class PlayRequestJson {
    public static final String REQUEST_ID = "9a1b2c3d-4e5f-4a6b-8c7d-0e1f2a3b4c5d";
    public static final String SPORT_ID = "3c2b1a00-9f8e-4d7c-8b6a-5f4e3d2c1b0a";
    public static final String OTHER_SPORT_ID = "6f5e4d3c-2b1a-4098-8f7e-6d5c4b3a2918";
    public static final String PARTICIPANT_ID = "1e2d3c4b-5a69-4788-9a0b-1c2d3e4f5a6b";
    /** 2099-10-05T11:00:00Z. */
    public static final long START = 4_094_881_200_000L;
    /** 2099-10-05T13:00:00Z. */
    public static final long END = START + 2 * 3_600_000L;

    private PlayRequestJson() {
    }

    /** A request for 2099-10-05 11:00-13:00 UTC with 2 spots, looking for intermediate to advanced players. */
    public static String request(String status, String myStatusJson, boolean host, String participantsJson) {
        return "{\"id\":\"" + REQUEST_ID + "\",\"sport_id\":\"" + SPORT_ID + "\","
                + "\"sport_name\":\"Badminton\",\"sport_slug\":\"badminton\","
                + "\"title\":\"Evening doubles\",\"description\":\"Bring a racket\","
                + "\"starts_at_utc\":\"2099-10-05T11:00:00+00:00\",\"ends_at_utc\":\"2099-10-05T13:00:00+00:00\","
                + "\"spots_needed\":2,\"accepted_count\":0,\"location_name\":\"District 1 hall\","
                + "\"min_skill_level\":\"intermediate\",\"max_skill_level\":\"advanced\","
                + "\"status\":\"" + status + "\","
                + "\"host\":{\"display_name\":\"Hana\",\"skill_level\":\"advanced\"},"
                + "\"my_participant_status\":" + myStatusJson + ","
                + "\"participants\":" + participantsJson + ","
                + (host ? "\"latitude\":10.776889,\"longitude\":106.700806," : "")
                + "\"created_at_utc\":\"2099-10-01T02:00:00.1234567+00:00\","
                + "\"updated_at_utc\":\"2099-10-01T02:00:00.1234567+00:00\"}";
    }

    public static String hostOpen() {
        return request("open", "null", true, "[]");
    }

    public static String hostWithParticipant(String participantStatus) {
        return request("open", "null", true, "[" + participant(participantStatus) + "]");
    }

    public static String playerView(String status, String myStatusJson) {
        return request(status, myStatusJson, false, "[]");
    }

    public static String participant(String status) {
        return "{\"id\":\"" + PARTICIPANT_ID + "\",\"display_name\":\"Minh\","
                + "\"skill_level\":\"intermediate\",\"status\":\"" + status + "\","
                + "\"requested_at_utc\":\"2099-10-02T08:30:00+00:00\"}";
    }

    public static String page(String itemsJson, int page, int pageSize, int totalCount) {
        return "{\"items\":" + itemsJson + ",\"page\":" + page + ",\"page_size\":" + pageSize
                + ",\"total_count\":" + totalCount + "}";
    }
}
