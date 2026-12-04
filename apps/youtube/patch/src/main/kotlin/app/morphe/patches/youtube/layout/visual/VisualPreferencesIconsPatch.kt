/*
 * Copyright (C) 2024-2026 anddea
 *
 * This file is part of the revanced-patches project:
 * https://github.com/anddea/revanced-patches
 *
 * Original author(s):
 * - anddea (https://github.com/anddea)
 *
 * Licensed under the GNU General Public License v3.0.
 * Modified by lavinhoque33, 2026-10-21.
 *
 * ------------------------------------------------------------------------
 * GPLv3 Section 7 – Additional Terms & Attribution Requirements
 * ------------------------------------------------------------------------
 *
 * This file contains substantial original work by the author(s) listed above.
 *
 * In accordance with Section 7 of the GNU General Public License v3.0,
 * the following additional terms apply to this file:
 *
 * 1. Source Credit Preservation (Section 7(b)): This specific copyright notice
 *    and the list of original authors above must be preserved in any copy
 *    or derivative work. You may add your own copyright notice below it,
 *    but you may not remove the original one.
 *
 * 2. Origin & Modification Marking (Section 7(c)): Modified versions must be
 *    clearly marked as such (e.g., by adding a "Modified by" line or a new
 *    copyright notice) and must not be misrepresented as the original work.
 *
 * 3. Version Control Attribution (Section 7(b)): Any ports or substantial
 *    modifications must retain historical authorship credit in version control
 *    systems (e.g., Git), listing original author(s) appropriately and
 *    modifiers as committers or co-authors.
 *
 * 4. User Interface Attribution (Section 7(b)): Any works containing or
 *    derived from this material must maintain a visible credit or
 *    acknowledgment to the original author(s) within the application's
 *    user interface (e.g., in an "About" or "Credits" section).
 */

package app.morphe.patches.youtube.layout.visual

import app.morphe.extension.shared.settings.SharedPreferenceIcons
import app.morphe.extension.shared.settings.SharedSettingsStrings
import app.morphe.extension.youtube.settings.PreferenceIcons
import app.morphe.extension.youtube.settings.VisualIconSettings
import app.morphe.patches.shared.bundledResource
import app.morphe.patches.shared.bundledResourceOrNull
import app.morphe.patches.shared.copyResources
import app.morphe.patches.shared.descendants
import app.morphe.patches.shared.layout.branding.addPreferenceDrawable
import app.morphe.patches.shared.layout.branding.installYouTubeRvxSettingsIconLayout
import app.morphe.patches.shared.layout.branding.preferenceVector
import app.morphe.patches.shared.layout.branding.resolvePreferenceIconKeys
import app.morphe.patches.shared.settings.installBackupPreferenceIcons
import app.morphe.patches.shared.settings.registerPreferenceIcons
import app.morphe.patches.youtube.YouTubePatchStrings
import app.morphe.patches.youtube.utils.compatibility.Constants.COMPATIBILITY_YOUTUBE
import app.morphe.patches.youtube.utils.patch.PatchList.VISUAL_PREFERENCES_ICONS_FOR_YOUTUBE
import app.morphe.patches.youtube.utils.settings.YouTubeSettingsPages
import app.morphe.patches.youtube.utils.settings.settingsPatch
import app.morphe.patches.youtube.utils.settings.youtubeSettings
import app.reseam.patch.PatchRuntime
import app.reseam.patch.patch
import app.reseam.patch.resourceRef
import app.reseam.patch.settings.section

private const val ICONS = "youtube/visual/icons"
private const val ENTRY_ICON = "revanced_settings_key_icon"
private const val CAIRO_ICON = "revanced_settings_cairo_key_icon"
private val entryStyles = listOf("regular", "bold", "bold_stock")
private val entryIcons = listOf(
    "extension", "gear", "yt_alt", "revanced", "revanced_colored", "rvx_letters", "rvx_letters_bold",
)
private val fixedWeightIcons = setOf("revanced_colored", "rvx_letters_bold")

@Suppress("unused")
val visualPreferencesIconsPatch = patch(VISUAL_PREFERENCES_ICONS_FOR_YOUTUBE.title) {
    description(VISUAL_PREFERENCES_ICONS_FOR_YOUTUBE.summary)
    compatibleWith(COMPATIBILITY_YOUTUBE)
    dependsOn(settingsPatch)

    val stockGlyphs = boolOption(
        "useStockIcons",
        title = YouTubePatchStrings.visualPreferencesIconsStockGlyphs,
        default = true,
    )
    settings(
        youtubeSettings,
        section(
            YouTubeSettingsPages.themeSettings, SharedSettingsStrings.sectionRvxSettingsTitle,
            VisualIconSettings.menuIcon, VisualIconSettings.style, VisualIconSettings.applyToAll,
        ),
    )

    execute {
        val parentIcons = SharedPreferenceIcons.appearance + PreferenceIcons.settingsMenu
        val paths = parentIcons + PreferenceIcons.rvx
        val aliases = paths.resolvePreferenceIconKeys()
        val template = bundledResource(ICONS, "drawable/icon.xml").decodeToString()
        for ((key, source) in aliases) {
            if (key != source) continue
            val name = "${key}_icon"
            val vector = template.replace("android:pathData=\"\"", "android:pathData=\"${paths.getValue(key)}\"")
            addPreferenceDrawable(name, vector)
            addPreferenceDrawable("${name}_bold", preferenceVector(vector, bold = true))
            addPreferenceDrawable("${name}_bold_stock", preferenceVector(vector, bold = true, stock = true))
        }
        resources.setStringArray("revanced_settings_icon_parent_keys", parentIcons.keys.toList())
        resources.setStringArray("revanced_settings_icon_aliases", aliases.mapNotNull { (key, source) ->
            "$key=$source".takeIf { key != source }
        })
        copyEntryVariants()
        installYouTubeRvxSettingsIconLayout()
        youtubeSettings.showIconsOf(paths.keys)
        registerPreferenceIcons(paths, emptySet())
        installBackupPreferenceIcons()
        installSettingsIconRows()
        VISUAL_PREFERENCES_ICONS_FOR_YOUTUBE.markIncluded()
    }

    afterDependents {
        if (options[stockGlyphs]) addYouTubeScreenIcons()
        val icons = PreferenceIcons.settingsMenu.resolvePreferenceIconKeys()
        listOf("settings_fragment", "settings_fragment_legacy").filter { resources.exists("xml", it) }.forEach { name ->
            resources.editXml("xml", name) {
                for (element in root.descendants()) {
                    val raw = element["android:key"] ?: continue
                    val key = resourceRef(raw)?.let(resources::getString) ?: raw.removePrefix("@string/")
                    val icon = icons[key]?.let { "${it}_icon" } ?: continue
                    if (resources.exists("drawable", icon)) element["android:icon"] = "@drawable/$icon"
                }
            }
        }
    }
}

private fun PatchRuntime.copyEntryVariants() {
    val base = bundledResource("$ICONS/extension", "drawable/$ENTRY_ICON.xml").decodeToString()
    addPreferenceDrawable(ENTRY_ICON, base)
    for (name in entryIcons) {
        val vector = bundledResourceOrNull("$ICONS/$name", "drawable/$ENTRY_ICON.xml")?.decodeToString() ?: continue
        for (style in entryStyles) {
            val bold = style != "regular" && name !in fixedWeightIcons
            val stock = style == "bold_stock"
            addPreferenceDrawable("${ENTRY_ICON}_${name}_$style", preferenceVector(vector, bold, stock))
            addPreferenceDrawable("${CAIRO_ICON}_${name}_$style", preferenceVector(vector, bold, stock, cairo = true))
        }
    }
}
