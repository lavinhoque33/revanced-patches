// Modified by lavin33, 2026-12-04.
@file:JvmName("SectionListAccess")

package app.morphe.extension.youtube.shared

import android.view.View
import app.reseam.runtime.Export

/** The list view of a section list controller, such as the list of the comments panel. */
@Export
external fun listView(sectionList: Any): View?

/**
 * Reloads the list as when its sort order is changed, if the list can be reloaded.
 *
 * @return If the list is reloaded.
 */
@Export
external fun reload(sectionList: Any): Boolean

/** Refreshes the list. Reloads it if it can be reloaded, otherwise loads it again. */
@Export
external fun refresh(sectionList: Any)
