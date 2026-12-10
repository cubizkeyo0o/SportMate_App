package com.sportmate.app.data.remote.interceptor;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.sportmate.app.testutil.FakeTokenStorage;
import com.sportmate.app.testutil.TestNetwork;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;
import okhttp3.mockwebserver.Dispatcher;
import okhttp3.mockwebserver.MockResponse;
import okhttp3.mockwebserver.MockWebServer;
import okhttp3.mockwebserver.RecordedRequest;
import okhttp3.mockwebserver.SocketPolicy;

/** {@link TokenAuthenticator} + {@link TokenRefresher} on the production client setup. */
public class TokenRefreshTest {
    private static final String REFRESH_PATH = "/api/v1/auth/refresh";

    private MockWebServer server;
    private FakeTokenStorage tokenStorage;
    private OkHttpClient client;
    private final AtomicInteger sessionExpiredCalls = new AtomicInteger();

    @Before
    public void setUp() throws Exception {
        server = new MockWebServer();
        server.start();
        tokenStorage = new FakeTokenStorage("access-old", "refresh-old");
        TokenRefresher refresher = TestNetwork.tokenRefresher(server, tokenStorage);
        refresher.addSessionExpiredListener(sessionExpiredCalls::incrementAndGet);
        client = new OkHttpClient.Builder()
                .addInterceptor(new AuthInterceptor(tokenStorage, server.url("/")))
                .authenticator(new TokenAuthenticator(refresher, server.url("/")))
                .build();
    }

    @After
    public void tearDown() throws Exception {
        server.shutdown();
    }

    @Test
    public void expiredAccessTokenIsRefreshedAndRequestRetried() throws Exception {
        server.enqueue(new MockResponse().setResponseCode(401));
        server.enqueue(tokens("access-new", "refresh-new"));
        server.enqueue(new MockResponse().setBody("{}"));

        assertEquals(200, getMe());

        RecordedRequest first = server.takeRequest();
        assertEquals("Bearer access-old", first.getHeader("Authorization"));
        RecordedRequest refresh = server.takeRequest();
        assertEquals(REFRESH_PATH, refresh.getPath());
        assertEquals("POST", refresh.getMethod());
        assertNull(refresh.getHeader("Authorization"));
        assertTrue(refresh.getBody().readUtf8().contains("\"refresh_token\":\"refresh-old\""));
        assertEquals("Bearer access-new", server.takeRequest().getHeader("Authorization"));
        assertEquals("access-new", tokenStorage.getAccessToken());
        assertEquals("refresh-new", tokenStorage.getRefreshToken());
        assertEquals(0, sessionExpiredCalls.get());
    }

    @Test
    public void concurrentUnauthorizedResponsesShareOneRefresh() throws Exception {
        AtomicInteger refreshCalls = new AtomicInteger();
        server.setDispatcher(new Dispatcher() {
            @Override
            public MockResponse dispatch(RecordedRequest request) {
                if (REFRESH_PATH.equals(request.getPath())) {
                    refreshCalls.incrementAndGet();
                    return tokens("access-new", "refresh-new").setBodyDelay(200, TimeUnit.MILLISECONDS);
                }
                return "Bearer access-new".equals(request.getHeader("Authorization"))
                        ? new MockResponse().setBody("{}")
                        : new MockResponse().setResponseCode(401);
            }
        });

        ExecutorService pool = Executors.newFixedThreadPool(5);
        try {
            List<Future<Integer>> results = new ArrayList<>();
            for (int i = 0; i < 5; i++) {
                results.add(pool.submit(this::getMe));
            }
            for (Future<Integer> result : results) {
                assertEquals(200, (int) result.get(10, TimeUnit.SECONDS));
            }
        } finally {
            pool.shutdownNow();
        }

        assertEquals(1, refreshCalls.get());
        assertEquals("refresh-new", tokenStorage.getRefreshToken());
    }

    @Test
    public void rejectedRefreshTokenClearsTokensAndReportsExpiry() throws Exception {
        server.enqueue(new MockResponse().setResponseCode(401));
        server.enqueue(new MockResponse().setResponseCode(401));

        assertEquals(401, getMe());

        assertEquals(2, server.getRequestCount());
        assertNull(tokenStorage.getAccessToken());
        assertNull(tokenStorage.getRefreshToken());
        assertEquals(1, sessionExpiredCalls.get());
    }

    @Test
    public void serverErrorDuringRefreshKeepsTokens() throws Exception {
        server.enqueue(new MockResponse().setResponseCode(401));
        server.enqueue(new MockResponse().setResponseCode(500));

        assertEquals(401, getMe());

        assertEquals("access-old", tokenStorage.getAccessToken());
        assertEquals("refresh-old", tokenStorage.getRefreshToken());
        assertEquals(0, sessionExpiredCalls.get());
    }

    @Test
    public void networkErrorDuringRefreshKeepsTokens() throws Exception {
        server.enqueue(new MockResponse().setResponseCode(401));
        server.enqueue(new MockResponse().setSocketPolicy(SocketPolicy.DISCONNECT_AT_START));

        assertEquals(401, getMe());

        assertEquals("access-old", tokenStorage.getAccessToken());
        assertEquals("refresh-old", tokenStorage.getRefreshToken());
        assertEquals(0, sessionExpiredCalls.get());
    }

    @Test
    public void retryThatIsStillUnauthorizedIsNotRefreshedAgain() throws Exception {
        server.enqueue(new MockResponse().setResponseCode(401));
        server.enqueue(tokens("access-new", "refresh-new"));
        server.enqueue(new MockResponse().setResponseCode(401));

        assertEquals(401, getMe());

        assertEquals(3, server.getRequestCount());
        assertEquals("refresh-new", tokenStorage.getRefreshToken());
    }

    @Test
    public void requestWithoutTokenIsNotRefreshed() throws Exception {
        tokenStorage.clear();
        server.enqueue(new MockResponse().setResponseCode(401));

        assertEquals(401, getMe());

        assertEquals(1, server.getRequestCount());
    }

    @Test
    public void authEndpointsAreNotRefreshed() throws Exception {
        server.enqueue(new MockResponse().setResponseCode(401));

        Request login = new Request.Builder()
                .url(server.url("/api/v1/auth/login"))
                .post(RequestBody.create("{}", MediaType.get("application/json")))
                .build();
        try (Response response = client.newCall(login).execute()) {
            assertEquals(401, response.code());
        }

        assertEquals(1, server.getRequestCount());
        assertEquals("refresh-old", tokenStorage.getRefreshToken());
    }

    @Test
    public void tokenAlreadyRefreshedByAnotherCallIsReusedWithoutRefreshing() throws Exception {
        tokenStorage.saveTokens("access-new", "refresh-new");
        server.enqueue(new MockResponse().setResponseCode(401));
        server.enqueue(new MockResponse().setBody("{}"));

        Request stale = new Request.Builder()
                .url(server.url("/api/v1/users/me"))
                .header("Authorization", "Bearer access-old")
                .build();
        try (Response response = client.newCall(stale).execute()) {
            assertEquals(200, response.code());
        }

        server.takeRequest();
        assertEquals("Bearer access-new", server.takeRequest().getHeader("Authorization"));
        assertEquals(2, server.getRequestCount());
    }

    @Test
    public void signOutDuringRefreshIsNotUndone() throws Exception {
        server.setDispatcher(new Dispatcher() {
            @Override
            public MockResponse dispatch(RecordedRequest request) {
                if (REFRESH_PATH.equals(request.getPath())) {
                    tokenStorage.clear(); // the user signs out while the refresh is in flight
                    return tokens("access-new", "refresh-new");
                }
                return new MockResponse().setResponseCode(401);
            }
        });

        assertEquals(401, getMe());

        assertNull(tokenStorage.getAccessToken());
        assertNull(tokenStorage.getRefreshToken());
        assertEquals(2, server.getRequestCount());
    }

    private int getMe() throws Exception {
        Request request = new Request.Builder().url(server.url("/api/v1/users/me")).build();
        try (Response response = client.newCall(request).execute()) {
            return response.code();
        }
    }

    private static MockResponse tokens(String accessToken, String refreshToken) {
        return new MockResponse().setBody("{\"access_token\":\"" + accessToken + "\",\"refresh_token\":\""
                + refreshToken + "\",\"token_type\":\"Bearer\",\"expires_in\":900,\"user\":null}");
    }
}
