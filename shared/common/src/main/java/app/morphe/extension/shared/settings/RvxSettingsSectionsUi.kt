/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0.
 * Written by lavinhoque33, 2026-12-05.
 * Modified by lavin33, 2026-12-04
 */

@file:Suppress("INVISIBLE_REFERENCE", "INVISIBLE_MEMBER")

package app.morphe.extension.shared.settings

import android.widget.ScrollView
import app.morphe.extension.shared.patches.SettingsNamePatch
import app.reseam.runtime.Export
import app.reseam.runtime.PageRow
import app.reseam.runtime.Reseam
import app.reseam.runtime.ReseamBundle
import app.reseam.runtime.RowGroup
import app.reseam.runtime.ui.TopBar
import app.reseam.runtime.ui.Ui
import app.reseam.runtime.ui.VectorImage
import app.reseam.runtime.ui.activity

object RvxSettingsSectionsUi {
    private const val BACKUP = "revanced_settings_screen_backup"
    private const val MUSIC_INFO = "revanced_app_info"
    private val infoIcon = VectorImage.stroked(
        "M 12 16 L 12 12 M 12 8 L 12.01 8",
        "M 22 12 C 22 17.52 17.52 22 12 22 C 6.48 22 2 17.52 2 12 " +
            "C 2 6.48 6.48 2 12 2 C 17.52 2 22 6.48 22 12 Z",
    )

    @JvmStatic
    @Export
    fun showBackupControls(bundle: ReseamBundle, page: String): Boolean =
        if (RvxSettingsUi.owns(bundle.name)) page == BACKUP else page.isEmpty()

    /** Reseam already renders headings for row groups, but not for leading page links. */
    @JvmStatic
    @Export
    fun groupRootLinks(groups: List<*>, bundle: ReseamBundle, page: String): List<*> {
        if (page.isNotEmpty() || !RvxSettingsUi.owns(bundle.name)) return groups
        val leading = groups.firstOrNull() as? RowGroup ?: return groups
        if (leading.rows.firstOrNull() !is PageRow.Link) return groups

        return buildList {
            var current: RowGroup? = null
            for (row in leading.rows) {
                val title = (row as PageRow.Link).page.heading
                if (current == null || title != current.title) {
                    current = RowGroup(title)
                    add(current)
                }
                current.rows.add(row)
            }
            for (index in 1 until groups.size) add(groups[index])
        }
    }

    @JvmStatic
    @Export
    fun installSearchToolbar(bar: TopBar, scroll: ScrollView, bundle: ReseamBundle, ui: Ui, page: String) {
        if (!RvxSettingsUi.owns(bundle.name)) return
        if (page.isNotEmpty()) {
            SettingsSearchUi.installPageToolbar(bar, scroll, ui)
            return
        }
        val musicInfo = bundle.schema.settingOrNull(MUSIC_INFO)
        bar.action(infoIcon, musicInfo?.title?.resolve(bundle.name) ?: SharedSettingsStrings.rvxSettingsAbout) {
            if (musicInfo != null) Reseam.runAction(bundle.name, MUSIC_INFO, activity(ui.context))
            else SettingsSearchUi.openPage(scroll, BACKUP)
        }
        val label = SettingsNamePatch.getCustomSettingsName()
            ?: scroll.context.resources.getIdentifier("revanced_settings_title", "string", scroll.context.packageName)
                .takeIf { it != 0 }?.let(scroll.context::getString)
            ?: SharedSettingsStrings.revancedSettingsTitle
        SettingsSearchUi.installToolbar(bar, scroll, ui, label)
    }
}
