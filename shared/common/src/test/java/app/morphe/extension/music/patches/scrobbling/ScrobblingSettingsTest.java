/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0.
 * Written by lavinhoque33, 2026-12-05.
 */
package app.morphe.extension.music.patches.scrobbling;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.json.JSONObject;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.io.IOException;

import app.morphe.extension.music.patches.MusicTestEnv;
import app.morphe.extension.music.settings.ScrobblingSettings;
import app.morphe.extension.shared.settings.LegacySettingsImport;
import app.morphe.extension.shared.settings.SettingValues;
import app.morphe.extension.shared.utils.Utils;
import app.reseam.runtime.Reseam;

@RunWith(RobolectricTestRunner.class)
@Config(manifest = Config.NONE, sdk = 28)
public class ScrobblingSettingsTest {
    private static final String SESSION_KEY = "morphe_music_lastfm_session_key";
    private static final String USER_NAME = "morphe_music_lastfm_username";
    private static final String TOKEN = "morphe_music_listenbrainz_token";

    @Before
    public void setUp() throws IOException {
        var context = RuntimeEnvironment.getApplication();
        Utils.setContext(context);
        MusicTestEnv.install(context);
        ScrobblingSettings.listenbrainzEnabled.reset();
        ScrobblingSettings.lastfmEnabled.reset();
        ScrobblingSettings.scrobblingMetadataCleanup.reset();
    }

    @Test
    public void metadataRowsNeedOneServiceNotBoth() {
        assertFalse(ScrobblingAvailability.isMetadataEnabled());

        ScrobblingSettings.listenbrainzEnabled.setValue(true);
        assertTrue(ScrobblingAvailability.isMetadataEnabled());

        ScrobblingSettings.listenbrainzEnabled.setValue(false);
        ScrobblingSettings.lastfmEnabled.setValue(true);
        assertTrue(ScrobblingAvailability.isMetadataEnabled());
    }

    @Test
    public void customRegexNeedsAServiceAndTheCleanupItExtends() {
        assertTrue(ScrobblingSettings.scrobblingMetadataCleanup.getValue());
        assertFalse(ScrobblingAvailability.isCustomRegexEnabled());

        ScrobblingSettings.lastfmEnabled.setValue(true);
        assertTrue(ScrobblingAvailability.isCustomRegexEnabled());

        ScrobblingSettings.scrobblingMetadataCleanup.setValue(false);
        assertFalse(ScrobblingAvailability.isCustomRegexEnabled());
    }

    @Test
    public void loginsStayOutOfExportedSettings() throws Exception {
        var file = new JSONObject().put("settings", new JSONObject()
                .put(SESSION_KEY, "session")
                .put(USER_NAME, "user")
                .put(TOKEN, "token")
                .put(ScrobblingSettings.lastfmEnabled.getKey(), true));

        LegacySettingsImport.removeExportSecrets(file, Reseam.bundle(SettingValues.bundle()));

        var exported = file.getJSONObject("settings");
        assertFalse(exported.has(SESSION_KEY));
        assertFalse(exported.has(USER_NAME));
        assertFalse(exported.has(TOKEN));
        assertEquals(1, exported.length());
    }
}
