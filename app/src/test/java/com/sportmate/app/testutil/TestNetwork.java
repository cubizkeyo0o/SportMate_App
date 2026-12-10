package com.sportmate.app.testutil;

import com.sportmate.app.data.local.TokenStorage;
import com.sportmate.app.data.remote.ApiCallExecutor;
import com.sportmate.app.data.remote.ApiErrorParser;
import com.sportmate.app.data.remote.api.AuthApi;
import com.sportmate.app.data.remote.interceptor.AuthInterceptor;
import com.sportmate.app.data.remote.interceptor.TokenRefresher;
import com.sportmate.app.di.NetworkModule;

import okhttp3.HttpUrl;
import okhttp3.OkHttpClient;
import okhttp3.mockwebserver.MockWebServer;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;

/**
 * Builds the production network stack against a MockWebServer. {@link #retrofit} has no token
 * refresh, so a 401 reaches the caller directly; TokenRefreshTest covers the refresh.
 */
public final class TestNetwork {
    private TestNetwork() {
    }

    public static Retrofit retrofit(MockWebServer server, TokenStorage tokenStorage) {
        HttpUrl baseUrl = server.url("/");
        OkHttpClient client = new OkHttpClient.Builder()
                .addInterceptor(new AuthInterceptor(tokenStorage, baseUrl))
                .build();
        return new Retrofit.Builder()
                .baseUrl(baseUrl)
                .client(client)
                .addConverterFactory(GsonConverterFactory.create(NetworkModule.provideGson()))
                .build();
    }

    /** A refresher whose refresh calls go to {@code server} on a client without authenticator. */
    public static TokenRefresher tokenRefresher(MockWebServer server, TokenStorage tokenStorage) {
        HttpUrl baseUrl = server.url("/");
        AuthApi refreshApi = build(baseUrl, new OkHttpClient()).create(AuthApi.class);
        return new TokenRefresher(tokenStorage, refreshApi);
    }

    private static Retrofit build(HttpUrl baseUrl, OkHttpClient client) {
        return new Retrofit.Builder()
                .baseUrl(baseUrl)
                .client(client)
                .addConverterFactory(GsonConverterFactory.create(NetworkModule.provideGson()))
                .build();
    }

    public static ApiCallExecutor executor() {
        return new ApiCallExecutor(new ApiErrorParser(NetworkModule.provideGson()));
    }
}
