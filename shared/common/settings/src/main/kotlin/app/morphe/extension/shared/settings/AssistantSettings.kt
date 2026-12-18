/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches/pull/5927
 *
 * Licensed under the GNU General Public License v3.0.
 * Modified by lavin33, 2026-12-04
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to this code.
 */

package app.morphe.extension.shared.settings

import app.reseam.patch.settings.Choice
import app.reseam.patch.settings.SettingsGroup
import app.reseam.patch.settings.TakesEffect
import app.reseam.patch.settings.action
import app.reseam.patch.settings.choice
import app.reseam.patch.settings.text
import app.reseam.patch.settings.toggle

/** The settings of the optional Settings assistant; rows appear only when the assistant patch is applied. */
object AssistantSettings : SettingsGroup(SharedSettingsStrings) {
    /** The explicitly selected on-device backend, or ordinary word search. */
    val settingsAiSearchType by choice(
        key = "morphe_settings_ai_search_type",
        default = "NONE",
        takesEffect = TakesEffect.IMMEDIATELY,
        icon = SharedPreferenceIcons.icon("morphe_settings_ai_search_type"),
        choices = listOf(
            Choice("NONE", SharedSettingsStrings.settingsAiSearchTypeEntryNone),
            Choice("GEMINI_NANO", SharedSettingsStrings.settingsAiSearchTypeEntryGeminiNano),
            Choice("GEMMA_EMBEDDINGS", SharedSettingsStrings.settingsAiSearchTypeEntryGemmaEmbeddings),
        ),
    )

    /** Status, deliberate download and removal of the selected model. */
    val settingsAssistantManageModel by action(
        key = "morphe_settings_assistant_manage_model",
        icon = SharedPreferenceIcons.icon("morphe_settings_ai_search_type"),
    )

    val settingsAiSearchGuideDismissed by toggle(default = false, key = "morphe_settings_ai_search_guide_dismissed")

    /** The install marker of the downloaded search model; empty while nothing complete is downloaded. */
    val settingsAssistantLocalModel by text(default = "", key = "morphe_settings_assistant_local_model")
}
