/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0 or later.
 * Modified by lavinhoque33, 2026-12-04.
 * Written by lavinhoque33, 2026-11-16.
 */
package app.morphe.extension.youtube.settings.preference;

import app.morphe.extension.youtube.settings.GeneralNavigationBarSettings;
import static org.junit.Assert.*;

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

import app.morphe.extension.shared.settings.SettingsMigrationTest;
import app.morphe.extension.shared.utils.Utils;
import app.reseam.runtime.Reseam;
import app.morphe.extension.youtube.shared.NavigationBar;
import app.morphe.extension.youtube.shared.NavigationBar.NavigationButton;

@RunWith(RobolectricTestRunner.class)
@Config(manifest = Config.NONE, sdk = 28)
public class NavigationBarOrderDialogTest {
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
        GeneralNavigationBarSettings.navigationBarOrder.setValue("");
        NavigationBar.setServerNavigationButtonOrder(List.of(NavigationButton.HOME, NavigationButton.SHORTS,
                NavigationButton.SUBSCRIPTIONS, NavigationButton.CREATE, NavigationButton.LIBRARY));
    }

    @Test
    public void acceptsServerOrderAndResetsCustomizedOrderToNative() {
        var serverOrder = NavigationBarOrderDialog.getCurrentOrder();
        assertEquals(NavigationButton.SUBSCRIPTIONS, serverOrder.get(2));
        assertEquals("", NavigationBarOrderDialog.serializeOrder(serverOrder, serverOrder));

        GeneralNavigationBarSettings.navigationBarOrder.setValue("LIBRARY,HOME,SHORTS,CREATE,SUBSCRIPTIONS");
        var pending = NavigationBarOrderDialog.getCurrentOrder();
        assertEquals(NavigationButton.LIBRARY, pending.get(0));
        assertEquals("LIBRARY,HOME,SHORTS,CREATE,SUBSCRIPTIONS",
                GeneralNavigationBarSettings.navigationBarOrder.getValue());
        assertTrue(NavigationBarOrderDialog.serializeOrder(pending, serverOrder).startsWith("LIBRARY,HOME,"));
    }

    @Test
    public void explicitSwapAgainstNativeOrderPersistsAcrossNewServerOrder() {
        var nativeOrder = NavigationBarOrderDialog.getCurrentOrder();
        var pending = new java.util.ArrayList<>(nativeOrder);
        java.util.Collections.swap(pending, 2, 3);
        var serialized = NavigationBarOrderDialog.serializeOrder(pending, nativeOrder);
        assertTrue(serialized.startsWith("HOME,SHORTS,CREATE,SUBSCRIPTIONS,"));
        GeneralNavigationBarSettings.navigationBarOrder.setValue(serialized);
        NavigationBar.setServerNavigationButtonOrder(List.of(NavigationButton.HOME, NavigationButton.LIBRARY));
        assertEquals(pending, NavigationBarOrderDialog.getCurrentOrder());
    }
}
