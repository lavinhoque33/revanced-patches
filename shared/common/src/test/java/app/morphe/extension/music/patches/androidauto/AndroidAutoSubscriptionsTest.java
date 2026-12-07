/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0.
 * Modified by lavinhoque33, 2026-12-04.
 */
package app.morphe.extension.music.patches.androidauto;

import static app.morphe.extension.music.patches.androidauto.AndroidAutoSubscriptions.Page;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import org.junit.Test;

import java.util.ArrayList;
import java.util.List;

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
}
