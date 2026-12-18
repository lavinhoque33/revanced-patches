/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0.
 * Modified by lavin33, 2026-12-04
 */

package app.morphe.patches.music.misc.assistant

import app.morphe.patches.music.utils.compatibility.Constants.COMPATIBILITY_YOUTUBE_MUSIC
import app.morphe.patches.music.utils.extension.sharedExtensionPatch
import app.morphe.patches.music.utils.patch.PatchList.SETTINGS_ASSISTANT
import app.morphe.patches.music.utils.settings.MusicSettingsPages
import app.morphe.patches.music.utils.settings.musicSettings
import app.morphe.patches.music.utils.settings.settingsPatch
import app.morphe.patches.shared.misc.assistant.installSettingsAssistant
import app.morphe.patches.shared.misc.assistant.reactToSettingsAssistant
import app.morphe.patches.shared.misc.assistant.settingsAssistantSettings
import app.morphe.patches.shared.misc.assistant.supportsSettingsAssistant
import app.reseam.patch.patch

/** The app versions the assistant is tested on; any other version keeps ordinary settings search. */
private val SUPPORTED_VERSIONS = setOf(
    "9.50.51",
    "9.45.51",
    "9.40.51",
    "9.15.51",
    "8.30.54",
    "8.28.54",
    "8.12.54",)

/**
 * Optional on-device AI for the settings search. Install only, and off unless the user turns it on: it needs
 * a manifest permission to reach AICore, and its own DEX is linked only when this patch applies.
 */
@Suppress("unused")
val settingsAssistantPatch = patch(SETTINGS_ASSISTANT.title) {
    description(SETTINGS_ASSISTANT.summary)
    enabledByDefault(false)
    compatibleWith(COMPATIBILITY_YOUTUBE_MUSIC)
    dependsOn(sharedExtensionPatch, settingsPatch)

    settings(musicSettings) {
        if (SETTINGS_ASSISTANT.included) settingsAssistantSettings(MusicSettingsPages.general) else emptyList()
    }

    execute {
        if (!supportsSettingsAssistant("YouTube Music", SUPPORTED_VERSIONS)) return@execute

        installSettingsAssistant()
        reactToSettingsAssistant()
        SETTINGS_ASSISTANT.markIncluded()
    }
}
