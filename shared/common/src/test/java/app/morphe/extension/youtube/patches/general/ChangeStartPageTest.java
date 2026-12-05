/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0.
 * Modified by lavinhoque33, 2026-12-04.
 */
package app.morphe.extension.youtube.patches.general;

import static org.junit.Assert.assertEquals;

import android.content.Intent;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.util.ReflectionHelpers;

import app.morphe.extension.shared.settings.SettingsMigrationTest;
import app.morphe.extension.shared.utils.Utils;
import app.reseam.runtime.Reseam;
import app.morphe.extension.youtube.settings.GeneralSettings;

@RunWith(RobolectricTestRunner.class)
@Config(manifest = Config.NONE)
public class ChangeStartPageTest {
    @Before
    public void openSettings() throws Exception {
        var app = RuntimeEnvironment.getApplication();
        ReflectionHelpers.setStaticField(Utils.class, "context", app);
        SettingsMigrationTest.installSettingsAssets(app);
        Reseam.init(app);
    }

    @Test
    @Config(sdk = 28)
    public void configuredStartPageOnlyOverridesTheFirstBrowseRequest() {
        // The generated shared test schema has the Music choices for this shared key.
        GeneralSettings.changeStartPage.setValue("SUBSCRIPTIONS");
        GeneralSettings.changeStartPageType.setValue(false);
        assertEquals("FEsubscriptions", ChangeStartPagePatch.overrideBrowseId("FEwhat_to_watch"));
        assertEquals("FEhistory", ChangeStartPagePatch.overrideBrowseId("FEhistory"));
    }

    @Test
    @Config(sdk = 29)
    public void launcherSearchDoesNotStealExternalVideoIntent() {
        GeneralSettings.changeStartPage.setValue("SEARCH");
        GeneralSettings.changeStartPageType.setValue(false);
        Intent external = new Intent(Intent.ACTION_VIEW);
        ChangeStartPagePatch.overrideIntentAction(external);
        assertEquals(Intent.ACTION_VIEW, external.getAction());

        Intent home = new Intent(Intent.ACTION_MAIN);
        ChangeStartPagePatch.overrideIntentAction(home);
        assertEquals("com.google.android.youtube.action.open.search", home.getAction());
    }
}
