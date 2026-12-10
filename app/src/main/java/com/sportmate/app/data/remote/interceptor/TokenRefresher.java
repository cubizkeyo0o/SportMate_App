package com.sportmate.app.data.remote.interceptor;

import androidx.annotation.Nullable;

import com.sportmate.app.data.local.TokenStorage;
import com.sportmate.app.data.remote.api.AuthApi;
import com.sportmate.app.data.remote.dto.AuthResponseDto;
import com.sportmate.app.data.remote.dto.RefreshTokenRequestDto;

import java.io.IOException;
import java.util.concurrent.CopyOnWriteArrayList;

import javax.inject.Inject;
import javax.inject.Named;
import javax.inject.Singleton;

import okhttp3.ResponseBody;
import retrofit2.Response;

/**
 * Exchanges the stored refresh token for a new token pair, one refresh at a time. The backend
 * rotates refresh tokens and treats a reused one as theft (it revokes every session of the user),
 * so concurrent 401s must share a single refresh: {@link #refresh} is synchronized, and a caller
 * whose failed token has already been replaced gets the new one without another call.
 *
 * <p>Uses an {@link AuthApi} on a client with no authenticator, so a refresh is never itself
 * refreshed. Never logs tokens.
 */
@Singleton
public final class TokenRefresher {
    private final TokenStorage tokenStorage;
    private final AuthApi refreshAuthApi;
    private final CopyOnWriteArrayList<Runnable> sessionExpiredListeners = new CopyOnWriteArrayList<>();

    @Inject
    public TokenRefresher(TokenStorage tokenStorage, @Named("refresh") AuthApi refreshAuthApi) {
        this.tokenStorage = tokenStorage;
        this.refreshAuthApi = refreshAuthApi;
    }

    /**
     * Called, on a background thread, after the backend rejected the refresh token and the stored
     * tokens were cleared, i.e. the user has to sign in again.
     */
    public void addSessionExpiredListener(Runnable listener) {
        sessionExpiredListeners.add(listener);
    }

    /**
     * Returns an access token to retry with after {@code failedAccessToken} got a 401, or null when
     * the request should fail with that 401. Blocks on the network; call it off the main thread.
     *
     * <ul>
     *   <li>Stored access token differs from the failed one: another call already refreshed it, so
     *       it is returned without a new refresh.</li>
     *   <li>Refresh succeeds: the new pair is stored, unless the user signed out meanwhile.</li>
     *   <li>Backend rejects the refresh token (400/401): tokens are cleared and the
     *       session-expired listeners are notified.</li>
     *   <li>Network or server error: tokens are kept so a later call can try again.</li>
     * </ul>
     */
    @Nullable
    public synchronized String refresh(String failedAccessToken) {
        String accessToken = tokenStorage.getAccessToken();
        String refreshToken = tokenStorage.getRefreshToken();
        if (accessToken == null || refreshToken == null) {
            return null;
        }
        if (!accessToken.equals(failedAccessToken)) {
            return accessToken;
        }

        Response<AuthResponseDto> response;
        try {
            response = refreshAuthApi.refresh(new RefreshTokenRequestDto(refreshToken)).execute();
        } catch (IOException | RuntimeException e) {
            return null;
        }

        if (response.isSuccessful()) {
            AuthResponseDto body = response.body();
            if (body == null || isBlank(body.accessToken) || isBlank(body.refreshToken)) {
                return null;
            }
            return tokenStorage.replaceTokens(refreshToken, body.accessToken, body.refreshToken)
                    ? body.accessToken
                    : null;
        }

        closeQuietly(response.errorBody());
        if ((response.code() == 400 || response.code() == 401)
                && tokenStorage.clearIfRefreshToken(refreshToken)) {
            for (Runnable listener : sessionExpiredListeners) {
                listener.run();
            }
        }
        return null;
    }

    private static boolean isBlank(@Nullable String value) {
        return value == null || value.isEmpty();
    }

    private static void closeQuietly(@Nullable ResponseBody body) {
        if (body != null) {
            body.close();
        }
    }
}
