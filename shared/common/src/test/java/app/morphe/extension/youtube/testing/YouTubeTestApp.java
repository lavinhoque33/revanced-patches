/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0.
 * Written by lavinhoque33, 2026-12-11
 * Modified by lavin33, 2026-12-04
 *
 * See the included NOTICE file for GPLv3 §7(b) and §7(c) terms that apply to this code.
 */

package app.morphe.extension.youtube.testing;

import android.app.Application;
import android.content.Context;
import android.content.pm.PackageInfo;

import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.util.ReflectionHelpers;

import app.morphe.extension.shared.settings.SettingsMigrationTest;
import app.morphe.extension.shared.utils.Utils;
import app.reseam.runtime.Reseam;

/**
 * Gives a Robolectric test the app context and version that the YouTube settings read when they load, and starts
 * the Reseam runtime on the generated settings and strings, so typed settings and their texts work as in the app.
 */
public final class YouTubeTestApp {

    private static Context previousReseamContext;

    private YouTubeTestApp() {
    }

    public static void install() throws Exception {
        Application app = RuntimeEnvironment.getApplication();
        PackageInfo info = new PackageInfo();
        info.packageName = app.getPackageName();
        info.applicationInfo = app.getApplicationInfo();
        info.versionName = "21.45.90";
        Shadows.shadowOf(app.getPackageManager()).installPackage(info);
        SettingsMigrationTest.installSettingsAssets(app);

        // Reseam keeps the first context it gets. An earlier test of the same sandbox may have given it an app whose
        // temporary assets are gone, so the strings would not load when the reading locale changes.
        previousReseamContext = ReflectionHelpers.getStaticField(Reseam.class, "app");
        ReflectionHelpers.setStaticField(Reseam.class, "app", null);
        Reseam.init(app);
        Utils.setContext(app);
    }

    /** Gives Reseam back the context it had before {@link #install()}, for the tests that run after. */
    public static void uninstall() {
        ReflectionHelpers.setStaticField(Reseam.class, "app", previousReseamContext);
        previousReseamContext = null;
    }
}
