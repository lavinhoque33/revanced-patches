/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0.
 * Modified by lavinhoque33, 2026-12-04.
 */
package app.morphe.extension.music.patches.androidauto;

import static app.morphe.extension.music.patches.androidauto.AndroidAutoSubscriptions.Page;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import android.os.Bundle;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.ArrayList;
import java.util.List;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class AndroidAutoSubscriptionsTest {
    @Test public void suggestionRootAfterPlaybackCannotStealSettingsOrOpenDownloadRefresh() {
        var subscriptions = new AndroidAutoSubscriptions<Runnable>();
        var refreshes = new ArrayList<String>();
        Object projection = new Object();
        Object suggestions = new Object();
        subscriptions.put(projection, Page.ROOT, () -> refreshes.add("projection-root"));
        subscriptions.put(projection, Page.SETTINGS, () -> refreshes.add("projection-settings"));
        subscriptions.put(projection, Page.DOWNLOAD_DETAIL, () -> refreshes.add("projection-open-playlist"));

        subscriptions.put(suggestions, Page.ROOT, () -> refreshes.add("suggestions-root"));
        subscriptions.put(suggestions, Page.SETTINGS, () -> refreshes.add("suggestions-settings"));
        subscriptions.settings(projection).run();
        subscriptions.downloadRefresh().forEach(Runnable::run);

        assertEquals("projection-settings", refreshes.remove(0));
        refreshes.sort(String::compareTo);
        assertEquals(List.of("projection-open-playlist", "suggestions-root"), refreshes);
        assertNull(subscriptions.settings(new Object()));

        subscriptions.remove(projection);
        refreshes.clear();
        subscriptions.downloadRefresh().forEach(Runnable::run);
        assertEquals(List.of("suggestions-root"), refreshes);
        assertNull(subscriptions.settings(projection));
    }

    @Test public void refreshPreservesTheCallbackVariantAndPageOfAnOpenCarFolder() {
        String folder = "playlists";
        Object projection = new Object();
        Object suggestions = new Object();
        var deliveredOptions = new ArrayList<Bundle>();
        AndroidAutoPatch.FolderReload browser = (requestedFolder, connection, options) -> {
            assertEquals(folder, requestedFolder);
            deliveredOptions.add(options);
        };

        var direct = new AndroidAutoPatch.FolderSubscription(browser, folder, projection, null);
        direct.reloadDownloadedRows();
        assertNull(deliveredOptions.remove(0));

        Bundle page = new Bundle();
        page.putInt("android.media.browse.extra.PAGE", 2);
        page.putInt("android.media.browse.extra.PAGE_SIZE", 20);
        var paged = new AndroidAutoPatch.FolderSubscription(browser, folder, suggestions, page);
        paged.reloadDownloadedRows();
        assertSame(page, deliveredOptions.remove(0));

        paged.reload(true);
        Bundle forced = deliveredOptions.remove(0);
        assertEquals(2, forced.getInt("android.media.browse.extra.PAGE"));
        assertEquals(20, forced.getInt("android.media.browse.extra.PAGE_SIZE"));
        String refresh = "com.google.android.apps.youtube.music.mediabrowser.force_refresh";
        assertTrue(forced.getBoolean(refresh));
        assertFalse(page.containsKey(refresh));
    }
}
