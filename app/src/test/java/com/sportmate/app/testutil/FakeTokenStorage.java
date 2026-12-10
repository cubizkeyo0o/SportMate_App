package com.sportmate.app.testutil;

import com.sportmate.app.data.local.TokenStorage;

public final class FakeTokenStorage implements TokenStorage {
    private volatile String accessToken;
    private volatile String refreshToken;

    public FakeTokenStorage() {
    }

    public FakeTokenStorage(String accessToken, String refreshToken) {
        this.accessToken = accessToken;
        this.refreshToken = refreshToken;
    }

    @Override
    public String getAccessToken() {
        return accessToken;
    }

    @Override
    public String getRefreshToken() {
        return refreshToken;
    }

    @Override
    public synchronized void saveTokens(String accessToken, String refreshToken) {
        this.accessToken = accessToken;
        this.refreshToken = refreshToken;
    }

    @Override
    public synchronized void clear() {
        accessToken = null;
        refreshToken = null;
    }

    @Override
    public synchronized boolean replaceTokens(String expectedRefreshToken, String accessToken, String refreshToken) {
        if (expectedRefreshToken == null || !expectedRefreshToken.equals(this.refreshToken)) {
            return false;
        }
        saveTokens(accessToken, refreshToken);
        return true;
    }

    @Override
    public synchronized boolean clearIfRefreshToken(String expectedRefreshToken) {
        if (expectedRefreshToken == null || !expectedRefreshToken.equals(refreshToken)) {
            return false;
        }
        clear();
        return true;
    }
}
