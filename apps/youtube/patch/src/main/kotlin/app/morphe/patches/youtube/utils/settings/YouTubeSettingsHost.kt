// Modified by lavinhoque33, 2026-12-05.
// Modified by lavinhoque33, 2026-12-04.

package app.morphe.patches.youtube.utils.settings

import app.morphe.extension.shared.settings.BaseAppSettings
import app.morphe.extension.shared.settings.SharedSettingsStrings
import app.morphe.patches.shared.misc.settings.YOUTUBE_SETTINGS_ENTRY_KEY
import app.morphe.patches.shared.misc.settings.YOUTUBE_SETTINGS_SECTION_KEY
import app.morphe.patches.shared.settings.applyPreferenceIcons
import app.morphe.patches.shared.settings.applySettingsSections
import app.morphe.patches.shared.settings.installNewSettingsIndicator
import app.morphe.patches.shared.settings.installRvxSettingsUi
import app.morphe.patches.shared.translations.applyTranslations
import app.morphe.patches.shared.settings.openSettingsFromPreferenceIntents
import app.morphe.patches.shared.settings.rvxAbout
import app.morphe.patches.shared.settings.rvxBrand
import app.morphe.patches.youtube.utils.compatibility.Constants.COMPATIBILITY_YOUTUBE
import app.reseam.patch.PatchRuntime
import app.reseam.patch.settings.opensSettings
import app.reseam.patch.settings.SettingsSection
import app.reseam.patch.settings.settingsHost
import app.reseam.patch.settings.stored

val youtubeSettings = settingsHost("youtube") {
    compatibleWith(COMPATIBILITY_YOUTUBE)
    brand(rvxBrand)
    about(rvxAbout)
    strings(SharedSettingsStrings)
    settings(*YouTubeSettingsLayout.BASE)
    settings(SettingsSection(null, listOf(BaseAppSettings.settingsSearchEntries, BaseAppSettings.settingsColorHistory)))
    layout(*YOUTUBE_SETTINGS_ORDER, stored(BaseAppSettings.settingsSearchEntries, BaseAppSettings.settingsColorHistory))
    placePagesLikeRvx()

    install {
        openSettingsFromPreferenceIntents()
        installNewSettingsIndicator()
        installRvxSettingsUi(music = false)
        applyPreferenceIcons()
        if (applySettingsSections()) groupCairoSettingsEntry()
        applyTranslations(filterRvxPicker = true)
    }
}

private const val SETTINGS_ENTRY_KEY = "revanced_settings"

/** Adds the settings row at the top of YouTube's settings, in the flat and the Cairo layout. */
internal fun PatchRuntime.addSettingsEntry(label: String) {
    resources.addString("${SETTINGS_ENTRY_KEY}_title", label)
    listOf("settings_fragment", "settings_fragment_cairo")
        .filter { resources.exists("xml", it) }
        .forEach { name ->
            resources.editXml("xml", name) {
                val row = createElement("Preference").apply {
                    this["android:key"] = "${SETTINGS_ENTRY_KEY}_key"
                    this["android:title"] = "@string/${SETTINGS_ENTRY_KEY}_title"
                    appendChild(createElement("intent").apply { opensSettings() })
                }
                val first = root.children.firstOrNull()
                if (first != null) root.insertBefore(row, first) else root.appendChild(row)
            }
        }
}

/**
 * The layout of the stock category titles of YouTube's Cairo settings, given the tag and layout of each of its rows.
 *
 * YouTube 21.45 and newer inflate their own category class (`SettingsSectionHeaderCategory`) instead of
 * `PreferenceCategory`, so a category is any element whose tag ends with `Category`.
 */
internal fun cairoCategoryLayout(rows: List<Pair<String, String?>>): String? =
    rows.firstOrNull { (tag, layout) -> tag.endsWith("Category") && !layout.isNullOrEmpty() }?.second

private fun PatchRuntime.groupCairoSettingsEntry() {
    if (!resources.exists("xml", YOUTUBE_CAIRO_SETTINGS)) return
    resources.editXml("xml", YOUTUBE_CAIRO_SETTINGS) {
        val entry = root.children.first { it["android:key"] == YOUTUBE_SETTINGS_ENTRY_KEY }
        val layout = cairoCategoryLayout(root.children.map { it.tag to it["android:layout"] })
        if (layout == null || !resources.exists("string", "settings")) {
            log.warn("Settings sections: no Cairo category layout or Settings label; keeping the native RVX entry.")
            return@editXml
        }
        val heading = createElement("PreferenceCategory").apply {
            this["android:key"] = YOUTUBE_SETTINGS_SECTION_KEY
            this["android:title"] = "@string/${SETTINGS_ENTRY_KEY}_title"
            this["android:layout"] = layout
            this["android:persistent"] = "false"
            this["app:iconSpaceReserved"] = "false"
        }
        root.insertBefore(heading, entry)
        heading.appendChild(entry)
        entry["android:title"] = "@string/settings"
        entry["android:persistent"] = "false"
    }
}
