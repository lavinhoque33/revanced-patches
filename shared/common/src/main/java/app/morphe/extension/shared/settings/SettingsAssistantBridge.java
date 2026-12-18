/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0.
 * Modified by lavin33, 2026-12-04
 */

package app.morphe.extension.shared.settings;

import android.app.Activity;
import android.view.View;

import androidx.annotation.Nullable;

import java.util.Collections;
import java.util.List;

/**
 * The attach point of the optional settings assistant. Ordinary search never needs it, and nothing here loads a
 * model or opens a connection: the assistant patch installs an implementation through {@link SettingsAssistants}.
 *
 * <p>Search hands the assistant visible setting texts only, and gets back references to placements, which it
 * resolves against the live index before showing them. Only Java types cross this interface, because the assistant
 * is a separate extension with its own copy of the Kotlin runtime.
 */
public interface SettingsAssistantBridge {
    /** True while an on-device model handles queries; such drafts stay local, even if the model is turned off. */
    boolean isOnDeviceSearchSelected();

    /**
     * Starts semantic work for a query submitted with Enter. The listener may be called on any thread, any number
     * of times; search drops what arrives after the query was edited, cleared, closed or submitted again.
     */
    void submit(String query, List<Entry> catalog, Listener listener);

    /** Stops any work for the current query. */
    void cancel();

    /**
     * The card that explains the assistant under an empty search bar, with its download and progress state, or
     * null when nothing is to be shown. The view keeps itself current; call on the main thread.
     */
    @Nullable
    View guide(Activity activity);

    interface Listener {
        /** A message to show while working, such as a model that is loading, or a final one such as no match. */
        void onStatus(CharSequence status);

        /** The final answer for the query; its lists are empty when nothing fits. */
        void onSuggestions(Suggestions suggestions);
    }

    /** A setting row on a page; {@code ordinal} tells repeated placements of a key on the same page apart. */
    final class Reference {
        public final String page;
        public final String key;
        public final int ordinal;

        public Reference(String page, String key, int ordinal) {
            this.page = page;
            this.key = key;
            this.ordinal = ordinal;
        }
    }

    /**
     * What the assistant may read about one setting: visible texts only, never a value.
     *
     * @param path      The page path, titles joined by an arrow.
     * @param summary   The first summary of the row, or empty.
     * @param options   The titles of the choices of a choice row.
     * @param text      Every visible text of the row, folded for matching.
     * @param pages     The ids of the page and of the pages above it, root first.
     * @param section   The title of the section the row sits in, or empty.
     * @param needs     The key of the row that turns this one on, or null.
     */
    final class Entry {
        public final Reference reference;
        public final String title;
        public final String path;
        public final String summary;
        public final List<String> options;
        public final String text;
        public final List<String> pages;
        public final String section;
        @Nullable
        public final String needs;

        public Entry(Reference reference, String title, String path, String summary, List<String> options,
                     String text, List<String> pages, String section, @Nullable String needs) {
            this.reference = reference;
            this.title = title;
            this.path = path;
            this.summary = summary;
            this.options = Collections.unmodifiableList(options);
            this.text = text;
            this.pages = Collections.unmodifiableList(pages);
            this.section = section;
            this.needs = needs;
        }
    }

    /** Best matches first, then settings that might help; either list may be empty. */
    final class Suggestions {
        public final CharSequence label;
        public final List<Reference> references;
        public final CharSequence moreLabel;
        public final List<Reference> more;

        public Suggestions(CharSequence label, List<Reference> references, CharSequence moreLabel,
                           List<Reference> more) {
            this.label = label;
            this.references = Collections.unmodifiableList(references);
            this.moreLabel = moreLabel;
            this.more = Collections.unmodifiableList(more);
        }
    }
}
