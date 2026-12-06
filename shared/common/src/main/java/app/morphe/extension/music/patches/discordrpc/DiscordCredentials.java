/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0.
 * Written by lavinhoque33, 2026-12-05.
 */
package app.morphe.extension.music.patches.discordrpc;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.annotation.Nullable;

import app.morphe.extension.shared.utils.Utils;

/**
 * The Discord login of the user, and the login that is still in progress.
 * <p>
 * These are kept in a store of their own and not in the settings. Every setting is part of the settings
 * export, and a login must never leave this device that way. The values are never logged.
 */
final class DiscordCredentials {

    private static final String STORE_NAME = "morphe_music_discord_rpc";
    private static final String KEY_ACCESS_TOKEN = "access_token";
    private static final String KEY_REFRESH_TOKEN = "refresh_token";
    private static final String KEY_TOKEN_EXPIRY = "token_expiry";
    private static final String KEY_USER_NAME = "user_name";
    private static final String KEY_LOGIN_STATE = "login_state";
    private static final String KEY_LOGIN_VERIFIER = "login_verifier";
    private static final String KEY_MORPHE_CHECKED = "morphe_login_checked";

    /**
     * Where the Morphe build of these patches kept its settings, and so the login it saved.
     */
    private static final String MORPHE_STORE_NAME = "revanced";
    private static final String MORPHE_KEY_PREFIX = "morphe_music_discord_rpc_";

    @Nullable
    private static DiscordCredentials instance;

    private final SharedPreferences store;

    /**
     * @param legacy The store of the Morphe build, or null to not look for a login there.
     */
    DiscordCredentials(SharedPreferences store, @Nullable SharedPreferences legacy) {
        this.store = store;
        if (legacy != null) {
            importMorpheLogin(legacy);
        }
    }

    static synchronized DiscordCredentials get() {
        if (instance == null) {
            Context context = Utils.getContext();
            instance = new DiscordCredentials(
                    context.getSharedPreferences(STORE_NAME, Context.MODE_PRIVATE),
                    context.getSharedPreferences(MORPHE_STORE_NAME, Context.MODE_PRIVATE));
        }
        return instance;
    }

    /**
     * Takes over the login of the Morphe build, once, when this app is updated in place from that build.
     * A login that was still in progress in that build is not taken over, since it can not be completed here.
     */
    private void importMorpheLogin(SharedPreferences legacy) {
        if (store.getBoolean(KEY_MORPHE_CHECKED, false)) return;

        SharedPreferences.Editor editor = store.edit().putBoolean(KEY_MORPHE_CHECKED, true);
        String refreshToken = textOf(legacy, MORPHE_KEY_PREFIX + KEY_REFRESH_TOKEN);
        if (!refreshToken.isEmpty() && getRefreshToken().isEmpty()) {
            editor.putString(KEY_REFRESH_TOKEN, refreshToken);
            editor.putString(KEY_ACCESS_TOKEN, textOf(legacy, MORPHE_KEY_PREFIX + KEY_ACCESS_TOKEN));
            editor.putLong(KEY_TOKEN_EXPIRY, longOf(legacy, MORPHE_KEY_PREFIX + KEY_TOKEN_EXPIRY));
            editor.putString(KEY_USER_NAME, textOf(legacy, MORPHE_KEY_PREFIX + KEY_USER_NAME));
        }
        editor.apply();
    }

    private static String textOf(SharedPreferences preferences, String key) {
        Object value = preferences.getAll().get(key);
        return value instanceof String ? (String) value : "";
    }

    /**
     * The Morphe build saved a long as text.
     */
    private static long longOf(SharedPreferences preferences, String key) {
        Object value = preferences.getAll().get(key);
        if (value instanceof Number) return ((Number) value).longValue();
        if (value instanceof String) {
            try {
                return Long.parseLong((String) value);
            } catch (NumberFormatException ignored) {
            }
        }
        return 0L;
    }

    String getAccessToken() {
        return store.getString(KEY_ACCESS_TOKEN, "");
    }

    String getRefreshToken() {
        return store.getString(KEY_REFRESH_TOKEN, "");
    }

    /**
     * @return When the access token expires, in milliseconds since the epoch. 0 if it is unknown or expired.
     */
    long getTokenExpiry() {
        return store.getLong(KEY_TOKEN_EXPIRY, 0L);
    }

    String getUserName() {
        return store.getString(KEY_USER_NAME, "");
    }

    String getLoginState() {
        return store.getString(KEY_LOGIN_STATE, "");
    }

    String getLoginVerifier() {
        return store.getString(KEY_LOGIN_VERIFIER, "");
    }

    void saveTokens(String accessToken, String refreshToken, long expiresAtMs) {
        store.edit()
                .putString(KEY_ACCESS_TOKEN, accessToken)
                .putString(KEY_REFRESH_TOKEN, refreshToken)
                .putLong(KEY_TOKEN_EXPIRY, expiresAtMs)
                .apply();
    }

    void saveUserName(String userName) {
        store.edit().putString(KEY_USER_NAME, userName).apply();
    }

    void saveLoginTransaction(String state, String verifier) {
        store.edit()
                .putString(KEY_LOGIN_STATE, state)
                .putString(KEY_LOGIN_VERIFIER, verifier)
                .apply();
    }

    void clearLoginTransaction() {
        store.edit().remove(KEY_LOGIN_STATE).remove(KEY_LOGIN_VERIFIER).apply();
    }

    /**
     * Makes the next access token request refresh the token.
     */
    void clearTokenExpiry() {
        store.edit().remove(KEY_TOKEN_EXPIRY).apply();
    }

    void clearAccount() {
        store.edit()
                .remove(KEY_ACCESS_TOKEN)
                .remove(KEY_REFRESH_TOKEN)
                .remove(KEY_TOKEN_EXPIRY)
                .remove(KEY_USER_NAME)
                .apply();
    }
}
