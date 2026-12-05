/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0.
 * Modified by lavinhoque33, 2026-12-04.
 * Written by lavinhoque33, 2026-11-29.
 */

package app.morphe.extension.youtube.settings.preference;

import app.morphe.extension.youtube.settings.GeneralToolbarSettings;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.content.pm.PackageInfo;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;

import java.lang.reflect.Field;
import java.util.List;

import app.morphe.extension.youtube.settings.GeneralToolbarSettings;
import app.morphe.extension.shared.settings.SettingsMigrationTest;
import app.morphe.extension.shared.utils.Utils;
import app.reseam.runtime.Reseam;
import app.morphe.extension.youtube.patches.general.ToolbarButton;

@RunWith(RobolectricTestRunner.class)
@Config(manifest = Config.NONE, sdk = 28)
public class ToolbarButtonOrderPreferenceTest {
    @Before
    public void setUp() throws Exception {
        var context = RuntimeEnvironment.getApplication();
        SettingsMigrationTest.installSettingsAssets(context);
        Reseam.init(context);
        PackageInfo packageInfo = new PackageInfo();
        packageInfo.packageName = context.getPackageName();
        packageInfo.versionName = "21.45.90";
        packageInfo.applicationInfo = context.getApplicationInfo();
        Shadows.shadowOf(context.getPackageManager()).installPackage(packageInfo);

        Field contextField = Utils.class.getDeclaredField("context");
        contextField.setAccessible(true);
        contextField.set(null, context);
        GeneralToolbarSettings.toolbarButtonOrder.setValue("");
    }

    private static void move(List<ToolbarButton> buttons, ToolbarButton button, int position) {
        buttons.remove(button);
        buttons.add(position, button);
    }

    @Test
    public void savingTheUnchangedOrderDoesNotRequestRelayout() {
        var pending = new ToolbarButtonOrderPreference.PendingOrder();
        assertEquals(ToolbarButton.defaultOrder(), pending.buttons);

        assertFalse(pending.save());
        assertEquals("", GeneralToolbarSettings.toolbarButtonOrder.getValue());
    }

    @Test
    public void savesAnEditedOrderWithEveryButton() {
        var pending = new ToolbarButtonOrderPreference.PendingOrder();
        move(pending.buttons, ToolbarButton.GHOST, 0);
        move(pending.buttons, ToolbarButton.SEARCH, pending.buttons.size() - 1);

        assertTrue(pending.save());
        assertEquals("ghost,cast,messages,create,notifications,settings,downloads,search",
                GeneralToolbarSettings.toolbarButtonOrder.getValue());
        assertEquals(pending.buttons, new ToolbarButtonOrderPreference.PendingOrder().buttons);
    }

    @Test
    public void savingTheSameOrderAgainIsNotAChange() {
        GeneralToolbarSettings.toolbarButtonOrder.setValue("search,ghost,cast,messages,create,notifications,settings,downloads");
        var pending = new ToolbarButtonOrderPreference.PendingOrder();

        assertFalse(pending.save());
        assertEquals("search,ghost,cast,messages,create,notifications,settings,downloads",
                GeneralToolbarSettings.toolbarButtonOrder.getValue());
    }

    @Test
    public void resetThenOkRestoresTheNativeToolbar() {
        GeneralToolbarSettings.toolbarButtonOrder.setValue("search,ghost,cast,messages,create,notifications,settings,downloads");
        var pending = new ToolbarButtonOrderPreference.PendingOrder();

        pending.reset();

        assertEquals(ToolbarButton.defaultOrder(), pending.buttons);
        assertTrue(pending.save());
        assertEquals("", GeneralToolbarSettings.toolbarButtonOrder.getValue());
    }

    @Test
    public void cancelKeepsTheSavedOrder() {
        GeneralToolbarSettings.toolbarButtonOrder.setValue("ghost,cast,messages,create,notifications,search,settings,downloads");
        var pending = new ToolbarButtonOrderPreference.PendingOrder();
        pending.reset();
        move(pending.buttons, ToolbarButton.DOWNLOADS, 0);

        // Cancel never calls save, so nothing is stored.
        assertEquals("ghost,cast,messages,create,notifications,search,settings,downloads",
                GeneralToolbarSettings.toolbarButtonOrder.getValue());
    }

    @Test
    public void movingTheButtonsBackToTheDefaultOrderRestoresTheNativeToolbar() {
        GeneralToolbarSettings.toolbarButtonOrder.setValue("search,ghost,cast,messages,create,notifications,settings,downloads");
        var pending = new ToolbarButtonOrderPreference.PendingOrder();
        move(pending.buttons, ToolbarButton.SEARCH, ToolbarButton.defaultOrder().indexOf(ToolbarButton.SEARCH));
        move(pending.buttons, ToolbarButton.GHOST, ToolbarButton.defaultOrder().indexOf(ToolbarButton.GHOST));
        move(pending.buttons, ToolbarButton.CAST, 0);
        move(pending.buttons, ToolbarButton.MESSAGES, 1);
        move(pending.buttons, ToolbarButton.CREATE, 2);
        move(pending.buttons, ToolbarButton.NOTIFICATIONS, 3);
        assertEquals(ToolbarButton.defaultOrder(), pending.buttons);

        assertTrue(pending.save());
        assertEquals("", GeneralToolbarSettings.toolbarButtonOrder.getValue());
    }

    @Test
    public void aStoredOrderOfAnotherVersionStillOpens() {
        GeneralToolbarSettings.toolbarButtonOrder.setValue("future-button,search,ghost");
        var pending = new ToolbarButtonOrderPreference.PendingOrder();

        assertEquals(ToolbarButton.defaultOrder().size(), pending.buttons.size());
        assertTrue(pending.buttons.containsAll(ToolbarButton.defaultOrder()));
    }

}
