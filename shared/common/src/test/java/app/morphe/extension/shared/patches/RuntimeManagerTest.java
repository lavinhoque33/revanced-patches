/*
 * Copyright (C) 2026 lavin33
 * Licensed under the GNU General Public License v3.0.
 * Written by lavin33, 2026-12-13.
 * Modified by lavin33, 2026-12-04.
 */
package app.morphe.extension.shared.patches;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import app.morphe.extension.shared.runtime.RuntimeProtocol;

@RunWith(RobolectricTestRunner.class)
@Config(manifest = Config.NONE, sdk = 33)
public class RuntimeManagerTest {
    public static class Music extends Activity {
        String installed;
        Intent launched;

        @Override public String getPackageName() { return RuntimeProtocol.MUSIC; }

        @Override public void startActivity(Intent intent) {
            String pkg = intent.getPackage();
            if (pkg != null && !pkg.equals(installed)) throw new ActivityNotFoundException();
            launched = intent;
        }
    }

    @Test
    public void hiddenLauncherOpensOnlyTheInstalledManager() {
        Music app = Robolectric.buildActivity(Music.class).setup().get();
        for (String pkg : new String[]{"app.reseam.manager", "app.universal.patch.manager"}) {
            app.installed = pkg;
            app.launched = null;
            PatchesUpdateNoticePatch.openManager(app);
            assertEquals(pkg, app.launched.getPackage());
            assertEquals(Intent.ACTION_MAIN, app.launched.getAction());
            assertTrue(app.launched.hasCategory(Intent.CATEGORY_LAUNCHER));
        }
    }
}
