/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0.
 * Modified by lavinhoque33, 2026-12-04.
 */
package app.morphe.extension.music.patches.androidauto;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.WeakHashMap;

/** Gearhead can browse and fetch media suggestions over separate connections. Values must not own the key. */
final class AndroidAutoSubscriptions<T> {
    enum Page { ROOT, SETTINGS, LIBRARY_ROOT, DOWNLOADS, DOWNLOAD_DETAIL, PLAYLISTS, PLAYLIST_DETAIL,
        LIBRARY, HOME, PODCASTS }

    private final WeakHashMap<Object, EnumMap<Page, T>> connections = new WeakHashMap<>();

    synchronized void put(Object connection, Page page, T subscription) {
        connections.computeIfAbsent(connection, ignored -> new EnumMap<>(Page.class)).put(page, subscription);
    }

    synchronized T settings(Object connection) {
        var pages = connections.get(connection);
        return pages == null ? null : pages.get(Page.SETTINGS);
    }

    synchronized List<T> pages(Page page) {
        List<T> subscriptions = new ArrayList<>(connections.size());
        for (var pages : connections.values()) add(subscriptions, pages.get(page));
        return subscriptions;
    }

    synchronized List<T> downloadRefresh() {
        List<T> subscriptions = new ArrayList<>(connections.size());
        for (var pages : connections.values()) {
            int before = subscriptions.size();
            add(subscriptions, pages.get(Page.DOWNLOAD_DETAIL));
            add(subscriptions, pages.get(Page.DOWNLOADS));
            add(subscriptions, pages.get(Page.LIBRARY_ROOT));
            // A cold, empty root may not yet have any Library subscription on this connection.
            if (subscriptions.size() == before) add(subscriptions, pages.get(Page.ROOT));
        }
        return subscriptions;
    }

    private static <T> void add(List<T> subscriptions, T subscription) {
        if (subscription != null) subscriptions.add(subscription);
    }

    synchronized void remove(Object connection) {
        connections.remove(connection);
    }

    synchronized void clearContent() {
        for (var pages : connections.values()) {
            pages.keySet().removeIf(page -> page != Page.ROOT && page != Page.SETTINGS);
        }
    }

    synchronized void clear() {
        connections.clear();
    }
}
