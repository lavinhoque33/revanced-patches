/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0.
 * Written by lavinhoque33, 2026-12-05.
 */
package app.morphe.extension.music.patches.discordrpc;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.content.SharedPreferences;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
@Config(manifest = Config.NONE, sdk = 28)
public class DiscordCredentialsTest {
    private final Context context = RuntimeEnvironment.getApplication();

    private SharedPreferences preferences(String name) {
        SharedPreferences preferences = context.getSharedPreferences(name, Context.MODE_PRIVATE);
        preferences.edit().clear().commit();
        return preferences;
    }

    private SharedPreferences morpheLogin() {
        SharedPreferences morphe = preferences("morphe");
        // The Morphe build saved a number as text.
        morphe.edit()
                .putString("morphe_music_discord_rpc_access_token", "old-access")
                .putString("morphe_music_discord_rpc_refresh_token", "old-refresh")
                .putString("morphe_music_discord_rpc_token_expiry", "1234567890123")
                .putString("morphe_music_discord_rpc_user_name", "someone")
                .putString("morphe_music_discord_rpc_login_state", "stale-state")
                .putString("morphe_music_discord_rpc_login_verifier", "stale-verifier")
                .commit();
        return morphe;
    }

    @Test
    public void theLoginOfTheMorpheBuildIsTakenOverOnce() {
        SharedPreferences store = preferences("store");

        DiscordCredentials credentials = new DiscordCredentials(store, morpheLogin());

        assertEquals("old-refresh", credentials.getRefreshToken());
        assertEquals("old-access", credentials.getAccessToken());
        assertEquals(1234567890123L, credentials.getTokenExpiry());
        assertEquals("someone", credentials.getUserName());
    }

    @Test
    public void aLoginInProgressInTheMorpheBuildIsNotTakenOver() {
        DiscordCredentials credentials = new DiscordCredentials(preferences("store"), morpheLogin());

        assertEquals("", credentials.getLoginState());
        assertEquals("", credentials.getLoginVerifier());
    }

    @Test
    public void aLogoutIsNotUndoneByTheMorpheLoginOnTheNextStart() {
        SharedPreferences store = preferences("store");
        SharedPreferences morphe = morpheLogin();
        DiscordCredentials first = new DiscordCredentials(store, morphe);
        first.clearAccount();

        DiscordCredentials second = new DiscordCredentials(store, morphe);

        assertEquals("", second.getRefreshToken());
        assertEquals("", second.getAccessToken());
    }

    @Test
    public void aLoginOfThisBuildIsNotReplacedByTheMorpheLogin() {
        SharedPreferences store = preferences("store");
        store.edit().putString("refresh_token", "new-refresh").commit();

        DiscordCredentials credentials = new DiscordCredentials(store, morpheLogin());

        assertEquals("new-refresh", credentials.getRefreshToken());
        assertEquals("", credentials.getAccessToken());
    }

    @Test
    public void theLoginTransactionIsClearedWithoutTheAccount() {
        DiscordCredentials credentials = new DiscordCredentials(preferences("store"), null);
        credentials.saveTokens("access", "refresh", 99L);
        credentials.saveLoginTransaction("state", "verifier");

        credentials.clearLoginTransaction();

        assertEquals("", credentials.getLoginState());
        assertEquals("", credentials.getLoginVerifier());
        assertEquals("refresh", credentials.getRefreshToken());
        assertTrue(credentials.getTokenExpiry() == 99L);
        assertFalse(credentials.getUserName().length() > 0);
    }
}
