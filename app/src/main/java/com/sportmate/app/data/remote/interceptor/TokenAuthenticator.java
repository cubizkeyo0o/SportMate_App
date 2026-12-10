package com.sportmate.app.data.remote.interceptor;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import javax.inject.Inject;
import javax.inject.Named;
import javax.inject.Singleton;

import okhttp3.Authenticator;
import okhttp3.HttpUrl;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.Route;

/**
 * Called by OkHttp when the API answers 401: refreshes the access token through
 * {@link TokenRefresher} and retries the request once with the new token. Returns null (the 401
 * reaches the caller) for other origins, the {@code api/v1/auth/} endpoints, requests sent without
 * a bearer token, a request that was already retried, or when no new token could be obtained.
 */
@Singleton
public final class TokenAuthenticator implements Authenticator {
    private static final String BEARER_PREFIX = "Bearer ";

    private final TokenRefresher tokenRefresher;
    private final HttpUrl apiBaseUrl;

    @Inject
    public TokenAuthenticator(TokenRefresher tokenRefresher, @Named("apiBaseUrl") HttpUrl apiBaseUrl) {
        this.tokenRefresher = tokenRefresher;
        this.apiBaseUrl = apiBaseUrl;
    }

    @Nullable
    @Override
    public Request authenticate(@Nullable Route route, @NonNull Response response) {
        Request request = response.request();
        if (response.priorResponse() != null
                || !AuthInterceptor.isApiOrigin(request.url(), apiBaseUrl)
                || isAuthEndpoint(request.url())) {
            return null;
        }

        String header = request.header(AuthInterceptor.HEADER_AUTHORIZATION);
        if (header == null || !header.startsWith(BEARER_PREFIX)) {
            return null;
        }

        String newAccessToken = tokenRefresher.refresh(header.substring(BEARER_PREFIX.length()));
        if (newAccessToken == null) {
            return null;
        }
        return request.newBuilder()
                .header(AuthInterceptor.HEADER_AUTHORIZATION, BEARER_PREFIX + newAccessToken)
                .build();
    }

    // Login, register, refresh and logout answer 401 for bad credentials or tokens; a refresh
    // cannot help them.
    private boolean isAuthEndpoint(HttpUrl url) {
        return url.encodedPath().startsWith(apiBaseUrl.encodedPath() + "api/v1/auth/");
    }
}
