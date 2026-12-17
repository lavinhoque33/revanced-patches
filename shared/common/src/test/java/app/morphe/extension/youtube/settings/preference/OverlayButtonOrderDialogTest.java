/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0.
 * Modified by lavin33, 2026-12-04.
 * Written by lavinhoque33, 2026-12-10.
 */

package app.morphe.extension.youtube.settings.preference;

import static app.morphe.extension.youtube.patches.overlaybutton.OverlayButton.ALWAYS_REPEAT;
import static app.morphe.extension.youtube.patches.overlaybutton.OverlayButton.COPY_VIDEO_URL;
import static app.morphe.extension.youtube.patches.overlaybutton.OverlayButton.MUTE_VOLUME;
import static app.morphe.extension.youtube.patches.overlaybutton.OverlayButton.SPEED_DIALOG;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.app.Application;
import android.content.pm.PackageInfo;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.util.ReflectionHelpers;

import java.util.List;

import app.morphe.extension.shared.settings.SettingsMigrationTest;
import app.morphe.extension.shared.utils.Utils;
import app.morphe.extension.youtube.patches.overlaybutton.OverlayButton;
import app.morphe.extension.youtube.settings.FeedVideoActionsSettings;
import app.reseam.runtime.Reseam;

@RunWith(RobolectricTestRunner.class)
@Config(manifest = Config.NONE, sdk = 28)
public class OverlayButtonOrderDialogTest {
    private static final List<OverlayButton> BUILD = List.of(SPEED_DIALOG, COPY_VIDEO_URL, MUTE_VOLUME, ALWAYS_REPEAT);

    private Object previousReseamContext;

    @Before
    public void setUp() throws Exception {
        Application app = RuntimeEnvironment.getApplication();
        PackageInfo packageInfo = new PackageInfo();
        packageInfo.packageName = app.getPackageName();
        packageInfo.versionName = "21.45.90";
        packageInfo.applicationInfo = app.getApplicationInfo();
        Shadows.shadowOf(app.getPackageManager()).installPackage(packageInfo);
        SettingsMigrationTest.installSettingsAssets(app);

        // Reseam keeps the first context it gets, so this test gives it its own and puts the earlier one back.
        previousReseamContext = ReflectionHelpers.getStaticField(Reseam.class, "app");
        ReflectionHelpers.setStaticField(Reseam.class, "app", null);
        Reseam.init(app);
        Utils.setContext(app);
        FeedVideoActionsSettings.overlayButtonsOrder.setValue("");
    }

    @After
    public void tearDown() {
        ReflectionHelpers.setStaticField(Reseam.class, "app", previousReseamContext);
    }

    private static String savedOrder() {
        return FeedVideoActionsSettings.overlayButtonsOrder.getValue();
    }

    @Test
    public void startsFromTheDefaultOrderAndSavingItStoresNothing() {
        var pending = new OverlayButtonOrderDialog.PendingOrder(BUILD);
        assertEquals(BUILD, pending.buttons);

        assertFalse(pending.save());
        assertEquals("", savedOrder());
    }

    @Test
    public void savesAnEditedOrderAndReopensWithIt() {
        var pending = new OverlayButtonOrderDialog.PendingOrder(BUILD);
        pending.buttons.remove(MUTE_VOLUME);
        pending.buttons.add(0, MUTE_VOLUME);
        pending.buttons.remove(COPY_VIDEO_URL);
        pending.buttons.add(COPY_VIDEO_URL);

        assertTrue(pending.save());
        assertEquals("mute_volume,speed_dialog,always_repeat,copy_video_url", savedOrder());
        assertEquals(pending.buttons, new OverlayButtonOrderDialog.PendingOrder(BUILD).buttons);
    }

    @Test
    public void resetRestoresTheDefaultOrderAndClearsTheSetting() {
        FeedVideoActionsSettings.overlayButtonsOrder.setValue("always_repeat,mute_volume");
        var pending = new OverlayButtonOrderDialog.PendingOrder(BUILD);
        assertEquals(List.of(ALWAYS_REPEAT, MUTE_VOLUME, SPEED_DIALOG, COPY_VIDEO_URL), pending.buttons);

        pending.reset();
        assertEquals(BUILD, pending.buttons);
        assertTrue(pending.save());
        assertEquals("", savedOrder());
    }

    @Test
    public void buttonsOfAnotherBuildAreDroppedWhenTheOrderIsSaved() {
        FeedVideoActionsSettings.overlayButtonsOrder.setValue("ghost_play,future_button,mute_volume");
        var pending = new OverlayButtonOrderDialog.PendingOrder(BUILD);
        assertEquals(List.of(MUTE_VOLUME, SPEED_DIALOG, COPY_VIDEO_URL, ALWAYS_REPEAT), pending.buttons);

        assertTrue(pending.save());
        assertEquals("mute_volume,speed_dialog,copy_video_url,always_repeat", savedOrder());
    }

    @Test
    public void everyButtonHasALabel() {
        for (OverlayButton button : OverlayButton.values()) {
            assertFalse(button.getKey(), OverlayButtonOrderDialog.getLabel(button).isEmpty());
        }
    }
}
