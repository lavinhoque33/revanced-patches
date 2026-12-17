/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0.
 * Modified by lavin33, 2026-12-04
 */
package app.morphe.extension.music.patches.lyrics.requests;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.robolectric.util.ReflectionHelpers.callInstanceMethod;
import static org.robolectric.util.ReflectionHelpers.ClassParameter.from;

import android.content.Context;

import org.json.JSONObject;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import app.morphe.extension.shared.settings.preference.PatchInformation;
import app.morphe.extension.shared.utils.Utils;
import app.reseam.runtime.Reseam;

/**
 * The Music app info dialog and request agents report the version stamped into the Reseam bundle, not a placeholder.
 * SDK 33 is used by no other test, so this class gets a sandbox whose Reseam runtime starts with this schema.
 */
@RunWith(RobolectricTestRunner.class)
@Config(manifest = Config.NONE, sdk = 33)
public class PatchesVersionTest {
    private static final String BUNDLE = "reseam/rvx-lavin";
    private static final String VERSION = "9.8.7-test";

    @Before
    public void setUp() throws Exception {
        var context = RuntimeEnvironment.getApplication();
        Utils.setContext(context);
        installSchemaWithVersion(context);
    }

    @Test
    public void patchesVersionIsTheBundleVersion() {
        assertEquals(VERSION, PatchInformation.patchesVersion());
        assertEquals(VERSION, PatchInformation.knownPatchesVersion());
    }

    @Test
    public void lyricsUserAgentCarriesTheBundleVersion() {
        assertTrue(LyricsRequests.userAgent(), LyricsRequests.userAgent().contains("(" + VERSION + ")"));
    }

    private static void installSchemaWithVersion(Context context) throws Exception {
        var schema = new JSONObject(Files.readString(Path.of("build/reseam/test/settings", BUNDLE, "settings.json")));
        schema.getJSONObject("bundle").put("version", VERSION);

        Path archive = Files.createTempFile(context.getCacheDir().toPath(), "reseam-assets", ".zip");
        writeAssets(archive, schema.toString());

        int cookie = callInstanceMethod(context.getAssets(), "addAssetPath", from(String.class, archive.toString()));
        assertTrue("Reseam settings assets could not be loaded", cookie > 0);
        Reseam.init(context);
    }

    private static void writeAssets(Path archive, String schema) throws IOException {
        try (ZipOutputStream zip = new ZipOutputStream(Files.newOutputStream(archive))) {
            zip.putNextEntry(new ZipEntry("assets/" + BUNDLE + "/settings.json"));
            zip.write(schema.getBytes(StandardCharsets.UTF_8));
        }
    }
}
