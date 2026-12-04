/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0 or later.
 * Modified by lavinhoque33, 2026-12-03
 * Written by lavinhoque33, 2026-11-16
 */
package app.morphe.extension.music.patches.general;

import static org.junit.Assert.*;

import android.app.Activity;
import android.content.Intent;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
@Config(manifest = Config.NONE, sdk = 28)
public class SettingsShortcutPatchTest {
    @Test
    public void tapSuppliesTheNativeRootFragment() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        Intent intent = SettingsShortcutPatch.nativeSettingsIntent(activity);

        assertEquals(activity.getPackageName(), intent.getComponent().getPackageName());
        assertEquals("com.google.android.apps.youtube.music.settings.SettingsCompatActivity",
                intent.getComponent().getClassName());
        assertEquals("com.google.android.apps.youtube.music.settings.fragment.SettingsHeadersFragment",
                intent.getStringExtra(":android:show_fragment"));
        assertTrue(intent.getBooleanExtra(":android:no_headers", false));
        assertNull(intent.getData());
    }

    @Test
    public void everyTapGetsAnIntentOfItsOwn() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        Intent first = SettingsShortcutPatch.nativeSettingsIntent(activity);
        Intent second = SettingsShortcutPatch.nativeSettingsIntent(activity);

        assertNotSame(first, second);
        assertEquals(first.getStringExtra(":android:show_fragment"), second.getStringExtra(":android:show_fragment"));
    }

    @Test
    public void boldIconWinsOverTheAppIcon() {
        assertEquals(11, SettingsShortcutPatch.shortcutIconId(() -> 22, 11, 33));
    }

    @Test
    public void gearFollowsTheAppIconStyleWhenNoBoldIconIsUsed() {
        assertEquals(22, SettingsShortcutPatch.shortcutIconId(() -> 22, 0, 33));
    }

    @Test
    public void regularIconIsTheFallbackWhenTheAppHasNoIcon() {
        assertEquals(33, SettingsShortcutPatch.shortcutIconId(null, 0, 33));
        assertEquals(33, SettingsShortcutPatch.shortcutIconId(() -> 0, 0, 33));
        assertEquals(33, SettingsShortcutPatch.shortcutIconId(() -> {
            throw new IllegalArgumentException("No icon type named SETTINGS");
        }, 0, 33));
    }
}
