package com.sportmate.app.data.local;

import androidx.annotation.Nullable;

/**
 * Stores the JWT access token and the refresh token of the signed-in user. Implementations must
 * be thread-safe (the auth interceptor reads from OkHttp threads) and must never log tokens.
 */
public interface TokenStorage {
    @Nullable
    String getAccessToken();

    @Nullable
    String getRefreshToken();

    void saveTokens(String accessToken, String refreshToken);

    void clear();

    /**
     * Saves a refreshed token pair only if the stored refresh token is still
     * {@code expectedRefreshToken}, so a refresh that finishes after sign-out (or after another
     * refresh) cannot bring old or stale tokens back. Atomic with the other writes.
     *
     * @return whether the tokens were saved
     */
    boolean replaceTokens(String expectedRefreshToken, String accessToken, String refreshToken);

    /**
     * Clears the tokens only if the stored refresh token is still {@code expectedRefreshToken}.
     * Atomic with the other writes.
     *
     * @return whether the tokens were cleared
     */
    boolean clearIfRefreshToken(String expectedRefreshToken);
}
