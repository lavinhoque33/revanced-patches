/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0.
 * Written by lavinhoque33, 2026-12-04.
 */
package app.morphe.extension.music.patches;

import static org.junit.Assert.assertTrue;
import static org.robolectric.util.ReflectionHelpers.callInstanceMethod;
import static org.robolectric.util.ReflectionHelpers.ClassParameter.from;

import android.content.Context;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import app.reseam.runtime.Reseam;

/**
 * Starts the Reseam runtime of a Robolectric test against the generated settings of the bundle, with the strings of
 * the shared and the Music settings, so setting values and their labels can be read like in the app.
 */
public final class MusicTestEnv {
    private static final String BUNDLE = "reseam/rvx-lavin";
    private static final String SHARED_STRINGS =
            "settings/build/generated/reseam/strings/json/reseam/strings/SharedSettingsStrings/default.json";
    private static final String MUSIC_STRINGS = "../../apps/youtube-music/settings/build/generated/reseam/strings/json/"
            + "reseam/strings/MusicSettingsStrings/default.json";

    private MusicTestEnv() {
    }

    public static void install(Context context) throws IOException {
        Path archive = Files.createTempFile(context.getCacheDir().toPath(), "reseam-assets", ".zip");
        try (ZipOutputStream zip = new ZipOutputStream(Files.newOutputStream(archive))) {
            zip.putNextEntry(new ZipEntry("assets/" + BUNDLE + "/settings.json"));
            Files.copy(Path.of("build/reseam/test/settings", BUNDLE, "settings.json"), zip);
            addStrings(zip, "SharedSettingsStrings", SHARED_STRINGS);
            addStrings(zip, "MusicSettingsStrings", MUSIC_STRINGS);
            zip.putNextEntry(new ZipEntry("assets/reseam/runtime/strings/default.json"));
            zip.write("{\"engine\":\"Powered by %s\"}".getBytes(StandardCharsets.UTF_8));
        }

        int cookie = callInstanceMethod(context.getAssets(), "addAssetPath", from(String.class, archive.toString()));
        assertTrue("Generated Reseam settings assets could not be loaded", cookie > 0);
        Reseam.init(context);
    }

    private static void addStrings(ZipOutputStream zip, String group, String source) throws IOException {
        zip.putNextEntry(new ZipEntry("assets/" + BUNDLE + "/strings/" + group + "/default.json"));
        Files.copy(Path.of(source), zip);
    }
}
