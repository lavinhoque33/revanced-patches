/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0.
 * Modified by lavin33, 2026-12-04
 */

package app.morphe.extension.shared.settings

/**
 * The attach point of the optional settings assistant. Ordinary search never needs it, and nothing here loads a
 * model or opens a connection: the assistant patch installs an implementation in [installed].
 *
 * Search hands the assistant visible setting texts only, and gets back references to placements, which it
 * resolves against the live index before showing them.
 */
interface SettingsAssistantBridge {
    /** True while an on-device model handles queries; such drafts stay local, even if the model is turned off. */
    fun isOnDeviceSearchSelected(): Boolean

    /**
     * Starts semantic work for a query submitted with Enter. [reply] is called at most once, on any thread; search
     * drops the reply when the query was edited, cleared, closed or submitted again meanwhile.
     */
    fun submit(query: String, catalog: List<Entry>, reply: (Suggestions) -> Unit)

    /** Stops any work for the current query. */
    fun cancel()

    /** A setting row on a page; [ordinal] tells repeated placements of a key on the same page apart. */
    class Reference(val page: String, val key: String, val ordinal: Int = 0)

    /** What the assistant may read about one placement: its visible title, page path and folded search text. */
    class Entry(val reference: Reference, val title: String, val path: String, val text: String)

    class Suggestions(val label: CharSequence, val references: List<Reference>)

    companion object {
        @JvmStatic
        @Volatile
        var installed: SettingsAssistantBridge? = null
    }
}
