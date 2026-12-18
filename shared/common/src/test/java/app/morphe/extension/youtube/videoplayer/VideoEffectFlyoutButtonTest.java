/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0.
 * Written by lavinhoque33, 2026-12-05.
 * Modified by lavin33, 2026-12-04.
 */
package app.morphe.extension.youtube.videoplayer;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import android.app.Activity;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import app.morphe.extension.shared.settings.SettingsMigrationTest;
import app.morphe.extension.shared.utils.Utils;
import app.morphe.extension.youtube.patches.player.OpenVideosFullscreenHookPatch;
import app.morphe.extension.youtube.patches.shorts.ShortsPatch;
import app.morphe.extension.youtube.settings.ShortsSettings;
import app.reseam.runtime.Reseam;

// A link can restart the app activity while the player flyout keeps its rows, which hold the old activity.
@RunWith(RobolectricTestRunner.class)
@Config(manifest = Config.NONE, sdk = 28)
public class VideoEffectFlyoutButtonTest {
    private static final String SHORT_ID = "0YKt2GzgHSo";

    @Before
    public void setUp() throws Exception {
        var app = RuntimeEnvironment.getApplication();
        SettingsMigrationTest.installSettingsAssets(app);
        Reseam.init(app);
        Utils.setContext(app);
    }

    @Test
    public void dialogUsesTheActivityThatReplacedADestroyedOne() {
        Activity oldActivity = Robolectric.buildActivity(Activity.class).setup().get();
        Utils.setActivity(oldActivity);
        assertSame(oldActivity, VideoEffectFlyoutButton.getLiveActivity());

        oldActivity.finish();
        // Until the restarted activity is known, there is no activity that can show the dialog.
        assertNull(VideoEffectFlyoutButton.getLiveActivity());

        Activity newActivity = Robolectric.buildActivity(Activity.class).setup().get();
        Utils.setActivity(newActivity);
        assertSame(newActivity, VideoEffectFlyoutButton.getLiveActivity());
    }

    @Test
    public void noActivityGivesNoDialog() {
        Utils.setActivity(null);

        assertNull(VideoEffectFlyoutButton.getLiveActivity());
    }

    @Test
    public void reloadingTheReelTargetsTheSameShortRatherThanWatchMetadata() {
        var uri = VideoEffectFlyoutButton.reloadUri(SHORT_ID, "unrelated-playlist", 7, true);

        assertEquals("https://www.youtube.com/shorts/" + SHORT_ID, uri.toString());
        assertNull(uri.getQuery());
    }

    @Test
    public void shortOpenedInTheRegularPlayerKeepsItsWatchRouteAndPlaybackPosition() {
        var uri = VideoEffectFlyoutButton.reloadUri(SHORT_ID, "PL_at_watch", 17, false);

        assertEquals("/watch", uri.getPath());
        assertEquals(SHORT_ID, uri.getQueryParameter("v"));
        assertEquals("PL_at_watch", uri.getQueryParameter("list"));
        assertEquals("17", uri.getQueryParameter("t"));
    }

    @Test
    public void regularVideoWithoutPlaylistOrPositionOpensItsPlainWatchLink() {
        var uri = VideoEffectFlyoutButton.reloadUri(SHORT_ID, "", 0, false);

        assertEquals("https://www.youtube.com/watch?v=" + SHORT_ID, uri.toString());
    }

    @Test
    public void onlyTheReopenedReelBypassesTheRegularPlayerPreference() {
        ShortsSettings.shortsPlayerType.setValue("REGULAR_PLAYER");
        ShortsPatch.keepEffectsReloadInShorts(SHORT_ID);

        try {
            assertTrue(ShortsPatch.openShortInRegularPlayer("unrelatedID"));
            assertFalse(ShortsPatch.openShortInRegularPlayer(SHORT_ID));
            assertTrue(ShortsPatch.openShortInRegularPlayer(SHORT_ID));
        } finally {
            ShortsSettings.shortsPlayerType.reset();
            OpenVideosFullscreenHookPatch.setOpenNextVideoFullscreen(null);
        }
    }

    @Test
    public void shortsPlayerPreferenceNeedsNoExemption() {
        ShortsSettings.shortsPlayerType.setValue("SHORTS_PLAYER");
        ShortsPatch.keepEffectsReloadInShorts(SHORT_ID);

        try {
            assertFalse(ShortsPatch.openShortInRegularPlayer(SHORT_ID));

            // Nothing was recorded, so switching the preference later does not carry an old exemption.
            ShortsSettings.shortsPlayerType.setValue("REGULAR_PLAYER");
            assertTrue(ShortsPatch.openShortInRegularPlayer(SHORT_ID));
        } finally {
            ShortsSettings.shortsPlayerType.reset();
            OpenVideosFullscreenHookPatch.setOpenNextVideoFullscreen(null);
        }
    }
}
