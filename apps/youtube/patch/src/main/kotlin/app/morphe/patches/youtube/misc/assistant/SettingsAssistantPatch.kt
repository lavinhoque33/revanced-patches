/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0.
 * Modified by lavin33, 2026-12-04
 */

package app.morphe.patches.youtube.misc.assistant

import app.morphe.patches.youtube.utils.compatibility.Constants.COMPATIBILITY_YOUTUBE
import app.morphe.patches.youtube.utils.extension.sharedExtensionPatch
import app.morphe.patches.youtube.utils.patch.PatchList.SETTINGS_ASSISTANT
import app.morphe.patches.youtube.utils.settings.YouTubeSettingsPages
import app.morphe.patches.youtube.utils.settings.youtubeSettings
import app.morphe.patches.youtube.utils.settings.settingsPatch
import app.morphe.patches.shared.misc.assistant.installSettingsAssistant
import app.morphe.patches.shared.misc.assistant.reactToSettingsAssistant
import app.morphe.patches.shared.misc.assistant.settingsAssistantSettings
import app.morphe.patches.shared.misc.assistant.supportsSettingsAssistant
import app.reseam.patch.patch

/** The app versions the assistant is tested on; any other version keeps ordinary settings search. */
private val SUPPORTED_VERSIONS = setOf(
    "21.39.525",
    "21.49.128",
    "21.45.90",
    "21.13.164",
    "20.05.46",)

/**
 * Optional on-device AI for the settings search. Install only, and off unless the user turns it on: it needs
 * a manifest permission to reach AICore, and its own DEX is linked only when this patch applies.
 */
@Suppress("unused")
val settingsAssistantPatch = patch(SETTINGS_ASSISTANT.title) {
    description(SETTINGS_ASSISTANT.summary)
    enabledByDefault(false)
    compatibleWith(COMPATIBILITY_YOUTUBE)
    dependsOn(sharedExtensionPatch, settingsPatch)

    settings(youtubeSettings) {
        if (SETTINGS_ASSISTANT.included) settingsAssistantSettings(YouTubeSettingsPages.general) else emptyList()
    }

    execute {
        if (!supportsSettingsAssistant("YouTube", SUPPORTED_VERSIONS)) return@execute

        installSettingsAssistant()
        reactToSettingsAssistant()
        SETTINGS_ASSISTANT.markIncluded()
    }
}
