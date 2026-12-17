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
 * Modified by lavin33, 2026-12-04.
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

package app.morphe.patches.music.layout.visual

import app.morphe.extension.music.settings.PreferenceIcons
import app.morphe.extension.shared.settings.SharedPreferenceIcons
import app.morphe.patches.music.MusicPatchStrings
import app.morphe.patches.music.utils.compatibility.Constants.COMPATIBILITY_YOUTUBE_MUSIC
import app.morphe.patches.music.utils.patch.PatchList.VISUAL_PREFERENCES_ICONS_FOR_YOUTUBE_MUSIC
import app.morphe.patches.music.utils.settings.musicSettings
import app.morphe.patches.music.utils.settings.settingsPatch
import app.morphe.patches.shared.bundledResource
import app.morphe.patches.shared.bundledResourceOrNull
import app.morphe.patches.shared.copyResources
import app.morphe.patches.shared.descendants
import app.morphe.patches.shared.layout.branding.addPreferenceDrawable
import app.morphe.patches.shared.layout.branding.installDynamicRvxSettingsIcon
import app.morphe.patches.shared.layout.branding.preferenceVector
import app.morphe.patches.shared.layout.branding.resolvePreferenceIconKeys
import app.morphe.patches.shared.settings.installBackupPreferenceIcons
import app.morphe.patches.shared.settings.registerPreferenceIcons
import app.reseam.patch.OptionPreset
import app.reseam.patch.patch
import app.reseam.patch.resourceRef

private const val ICONS = "music/visual/icons"
private const val ENTRY_ICON = "revanced_settings_icon"
private val fixedWeightIcons = setOf("revanced_colored", "rvx_letters_bold")

@Suppress("unused")
val visualPreferencesIconsPatch = patch(VISUAL_PREFERENCES_ICONS_FOR_YOUTUBE_MUSIC.title) {
    description(VISUAL_PREFERENCES_ICONS_FOR_YOUTUBE_MUSIC.summary)
    compatibleWith(COMPATIBILITY_YOUTUBE_MUSIC)
    dependsOn(settingsPatch)

    val menuIcon = stringOption(
        key = "settingsMenuIcon",
        default = "extension",
        presets = listOf(
            OptionPreset(MusicPatchStrings.visualPreferencesIconsSettingsMenuIconExtension, "extension"),
            OptionPreset(MusicPatchStrings.visualPreferencesIconsSettingsMenuIconGear, "gear"),
            OptionPreset(MusicPatchStrings.visualPreferencesIconsSettingsMenuIconYtAlt, "yt_alt"),
            OptionPreset(MusicPatchStrings.visualPreferencesIconsSettingsMenuIconRevanced, "revanced"),
            OptionPreset(MusicPatchStrings.visualPreferencesIconsSettingsMenuIconRevancedColored, "revanced_colored"),
            OptionPreset(MusicPatchStrings.visualPreferencesIconsSettingsMenuIconRvxLetters, "rvx_letters"),
            OptionPreset(MusicPatchStrings.visualPreferencesIconsSettingsMenuIconRvxLettersBold, "rvx_letters_bold"),
        ),
        title = MusicPatchStrings.visualPreferencesIconsSettingsMenuIcon,
        description = MusicPatchStrings.visualPreferencesIconsSettingsMenuIconDescription,
        required = true,
    )
    val applyToAll = boolOption(
        key = "applyToAll",
        default = true,
        title = MusicPatchStrings.visualPreferencesIconsApplyToAll,
        description = MusicPatchStrings.visualPreferencesIconsApplyToAllDescription,
        required = true,
    )
    val iconStyle = stringOption(
        key = "iconStyle",
        default = "regular",
        presets = listOf(
            OptionPreset(MusicPatchStrings.visualPreferencesIconsStyleRegular, "regular"),
            OptionPreset(MusicPatchStrings.visualPreferencesIconsStyleBold, "bold"),
            OptionPreset(MusicPatchStrings.visualPreferencesIconsStyleBoldStock, "bold_stock"),
        ),
        title = MusicPatchStrings.visualPreferencesIconsStyle,
        description = MusicPatchStrings.visualPreferencesIconsStyleDescription,
        allowCustom = false,
        required = true,
    )

    var headerIconRow = false

    execute {
        val type = options[menuIcon].lowercase().replace(" ", "_")
        val style = options[iconStyle]
        val bold = style != "regular"
        val stock = style == "bold_stock"
        val allRows = options[applyToAll]
        val menuPaths = SharedPreferenceIcons.appearance + PreferenceIcons.settingsMenu
        val paths = if (allRows) menuPaths + PreferenceIcons.rvx else menuPaths
        val icons = paths.resolvePreferenceIconKeys()
        val template = bundledResource(ICONS, "drawable/icon.xml").decodeToString()
        for ((key, source) in icons) {
            if (key != source) continue
            val vector = template.replace("android:pathData=\"\"", "android:pathData=\"${paths.getValue(key)}\"")
            addPreferenceDrawable("${key}_icon", preferenceVector(vector, bold, stock))
        }

        val entry = bundledResourceOrNull("$ICONS/$type", "drawable/$ENTRY_ICON.xml")
            ?: bundledResource("$ICONS/extension", "drawable/$ENTRY_ICON.xml")
        addPreferenceDrawable(
            ENTRY_ICON,
            preferenceVector(entry.decodeToString(), bold && type !in fixedWeightIcons, stock),
        )
        if (stock) resources.addDimen("revanced_stock_preference_icon_size", "24dp")
        if (bold) resources.copyResources("$ICONS/bold", "drawable", "revanced_toolbar_settings_shortcut_icon_bold.xml")
        installDynamicRvxSettingsIcon(ENTRY_ICON)

        musicSettings.showIconsOf(paths.keys)
        if (allRows) registerPreferenceIcons(paths, emptySet())
        if (bold) installMusicPreferenceIconRows(rvxListIconMarginEndDp(stock))
        headerIconRow = installHeaderIconRow(stock)
        installBackupPreferenceIcons()
        VISUAL_PREFERENCES_ICONS_FOR_YOUTUBE_MUSIC.markIncluded()
    }

    afterDependents {
        val icons = PreferenceIcons.settingsMenu.resolvePreferenceIconKeys()
        resources.editXml("xml", "settings_headers") {
            for (element in root.descendants()) {
                val raw = element["android:key"] ?: continue
                val key = resourceRef(raw)?.let(resources::getString) ?: raw.removePrefix("@string/")
                val icon = icons[key]?.let { "${it}_icon" } ?: continue
                if (resources.exists("drawable", icon)) element["android:icon"] = "@drawable/$icon"
            }
            // The native rows and the RVX entry: the label follows the icon like in YouTube's settings.
            if (headerIconRow) root.descendants().forEach(::setHeaderIconLayout)
        }
    }
}
