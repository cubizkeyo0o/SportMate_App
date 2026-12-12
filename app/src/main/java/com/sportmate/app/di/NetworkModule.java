package com.sportmate.app.di;

import android.content.Context;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.sportmate.app.BuildConfig;
import com.sportmate.app.data.remote.api.AuthApi;
import com.sportmate.app.data.remote.api.BookingApi;
import com.sportmate.app.data.remote.api.CourtDiscoveryApi;
import com.sportmate.app.data.remote.api.CourtManagementApi;
import com.sportmate.app.data.remote.api.CourtMediaApi;
import com.sportmate.app.data.remote.api.HealthApi;
import com.sportmate.app.data.remote.api.PlayRequestApi;
import com.sportmate.app.data.remote.api.SportApi;
import com.sportmate.app.data.remote.api.UserApi;
import com.sportmate.app.data.remote.interceptor.AuthInterceptor;
import com.sportmate.app.data.remote.interceptor.TokenAuthenticator;

import java.io.File;
import java.util.concurrent.TimeUnit;

import javax.inject.Named;
import javax.inject.Singleton;

import dagger.Module;
import dagger.Provides;
import dagger.hilt.InstallIn;
import dagger.hilt.android.qualifiers.ApplicationContext;
import dagger.hilt.components.SingletonComponent;
import okhttp3.Cache;
import okhttp3.HttpUrl;
import okhttp3.OkHttpClient;
import okhttp3.logging.HttpLoggingInterceptor;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;

@Module
@InstallIn(SingletonComponent.class)
public final class NetworkModule {
    private static final long IMAGE_CACHE_BYTES = 50L * 1024 * 1024;

    private NetworkModule() {
    }

    // DTOs name their JSON fields explicitly with @SerializedName.
    @Provides
    @Singleton
    public static Gson provideGson() {
        return new GsonBuilder().create();
    }

    /** From BuildConfig.API_BASE_URL; see app/build.gradle for how to override it. */
    @Provides
    @Singleton
    @Named("apiBaseUrl")
    public static HttpUrl provideApiBaseUrl() {
        return HttpUrl.get(BuildConfig.API_BASE_URL);
    }

    /** Client for every API call: attaches the access token and refreshes it on 401. */
    @Provides
    @Singleton
    public static OkHttpClient provideOkHttpClient(
            AuthInterceptor authInterceptor,
            TokenAuthenticator tokenAuthenticator) {
        OkHttpClient.Builder builder = baseClientBuilder()
                .addInterceptor(authInterceptor)
                .authenticator(tokenAuthenticator);
        addDebugLogging(builder);
        return builder.build();
    }

    /**
     * Client for {@code POST api/v1/auth/refresh} only: no token and no authenticator, so a
     * rejected refresh is never refreshed again.
     */
    @Provides
    @Singleton
    @Named("refresh")
    public static OkHttpClient provideRefreshOkHttpClient() {
        OkHttpClient.Builder builder = baseClientBuilder();
        addDebugLogging(builder);
        return builder.build();
    }

    /**
     * Client for photos (uploaded ones and those on other sites): no access token is ever sent with
     * them, and they are cached on disk so a gallery does not download them again.
     */
    @Provides
    @Singleton
    @Named("images")
    public static OkHttpClient provideImageOkHttpClient(@ApplicationContext Context context) {
        return baseClientBuilder()
                .cache(new Cache(new File(context.getCacheDir(), "images"), IMAGE_CACHE_BYTES))
                .build();
    }

    private static OkHttpClient.Builder baseClientBuilder() {
        return new OkHttpClient.Builder()
                .connectTimeout(15, TimeUnit.SECONDS)
                .readTimeout(15, TimeUnit.SECONDS);
    }

    private static void addDebugLogging(OkHttpClient.Builder builder) {
        if (BuildConfig.DEBUG) {
            // BASIC logs only the request line and status: no headers, no bodies (which carry
            // tokens and passwords). Redaction guards against the level being raised to HEADERS.
            HttpLoggingInterceptor logging = new HttpLoggingInterceptor();
            logging.redactHeader(AuthInterceptor.HEADER_AUTHORIZATION);
            logging.redactHeader("Cookie");
            logging.redactHeader("Set-Cookie");
            logging.setLevel(HttpLoggingInterceptor.Level.BASIC);
            builder.addInterceptor(logging);
        }
    }

    @Provides
    @Singleton
    public static Retrofit provideRetrofit(
            @Named("apiBaseUrl") HttpUrl apiBaseUrl,
            OkHttpClient client,
            Gson gson) {
        return new Retrofit.Builder()
                .baseUrl(apiBaseUrl)
                .client(client)
                .addConverterFactory(GsonConverterFactory.create(gson))
                .build();
    }

    @Provides
    @Singleton
    public static HealthApi provideHealthApi(Retrofit retrofit) {
        return retrofit.create(HealthApi.class);
    }

    @Provides
    @Singleton
    public static AuthApi provideAuthApi(Retrofit retrofit) {
        return retrofit.create(AuthApi.class);
    }

    /** AuthApi on the refresh client; used only by TokenRefresher. */
    @Provides
    @Singleton
    @Named("refresh")
    public static AuthApi provideRefreshAuthApi(
            @Named("apiBaseUrl") HttpUrl apiBaseUrl,
            @Named("refresh") OkHttpClient refreshClient,
            Gson gson) {
        return new Retrofit.Builder()
                .baseUrl(apiBaseUrl)
                .client(refreshClient)
                .addConverterFactory(GsonConverterFactory.create(gson))
                .build()
                .create(AuthApi.class);
    }

    @Provides
    @Singleton
    public static UserApi provideUserApi(Retrofit retrofit) {
        return retrofit.create(UserApi.class);
    }

    @Provides
    @Singleton
    public static SportApi provideSportApi(Retrofit retrofit) {
        return retrofit.create(SportApi.class);
    }

    @Provides
    @Singleton
    public static CourtDiscoveryApi provideCourtDiscoveryApi(Retrofit retrofit) {
        return retrofit.create(CourtDiscoveryApi.class);
    }

    @Provides
    @Singleton
    public static BookingApi provideBookingApi(Retrofit retrofit) {
        return retrofit.create(BookingApi.class);
    }

    @Provides
    @Singleton
    public static PlayRequestApi providePlayRequestApi(Retrofit retrofit) {
        return retrofit.create(PlayRequestApi.class);
    }

    @Provides
    @Singleton
    public static CourtManagementApi provideCourtManagementApi(Retrofit retrofit) {
        return retrofit.create(CourtManagementApi.class);
    }

    @Provides
    @Singleton
    public static CourtMediaApi provideCourtMediaApi(Retrofit retrofit) {
        return retrofit.create(CourtMediaApi.class);
    }
}
