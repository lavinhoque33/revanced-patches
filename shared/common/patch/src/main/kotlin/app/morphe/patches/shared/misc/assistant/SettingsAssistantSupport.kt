/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches/pull/5927
 *
 * Licensed under the GNU General Public License v3.0.
 * Modified by lavin33, 2026-12-04
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to this code.
 */

package app.morphe.patches.shared.misc.assistant

import app.morphe.extension.assistant.bindings.AssistantEntry
import app.morphe.extension.shared.settings.AssistantSettings
import app.morphe.extension.shared.settings.bindings.SettingsAssistants
import app.reseam.patch.PatchRuntime
import app.reseam.patch.replace
import app.reseam.patch.settings.SettingsPage
import app.reseam.patch.settings.onAction
import app.reseam.patch.settings.onChange
import app.reseam.patch.settings.onSummary
import app.reseam.patch.settings.section
import app.reseam.patch.settings.stored

private const val AICORE_PACKAGE = "com.google.android.aicore"
private val ASSISTANT_PERMISSIONS = listOf(
    "com.google.android.apps.aicore.service.BIND_SERVICE",
    "android.permission.ACCESS_NETWORK_STATE",
)
private const val LICENSE_ASSET = "rvx-assistant-apache-2.0.txt"

private object SettingsAssistantResources

/** The rows of the assistant: the type of on-device search and the model management. */
fun settingsAssistantSettings(page: SettingsPage) = listOf(
    section(page, page.title, AssistantSettings.settingsAiSearchType, AssistantSettings.settingsAssistantManageModel),
    stored(AssistantSettings.settingsAiSearchGuideDismissed, AssistantSettings.settingsAssistantLocalModel),
)

/**
 * The assistant is tested on the app versions its patch lists. Any other version keeps ordinary search; this
 * is checked before anything is added, so a skipped patch leaves no row, DEX, permission or asset behind.
 */
fun PatchRuntime.supportsSettingsAssistant(appName: String, versions: Set<String>): Boolean {
    val version = manifest.versionName
    if (version in versions) return true

    log.warn("Settings assistant: $appName $version is not supported; keeping ordinary search.")
    return false
}

/**
 * Links the assistant into the settings search and gives it what it needs: the permission to ask AICore for
 * Gemini Nano, the visibility of the AICore package, and the license text its dialog shows.
 *
 * Install only: the manifest edit makes the engine skip this patch whole for a mounted app, whose manifest stays
 * stock, so a mount build holds neither the assistant DEX nor its rows.
 */
fun PatchRuntime.installSettingsAssistant() {
    SettingsAssistants.attach.target.replace {
        AssistantEntry.attach()
        returnVoid()
    }

    manifest.edit {
        for (permission in ASSISTANT_PERMISSIONS) {
            if (findByTag("uses-permission").none { it["android:name"] == permission }) {
                root.appendChild(createElement("uses-permission").apply { this["android:name"] = permission })
            }
        }

        val queries = findByTag("queries").firstOrNull()
            ?: createElement("queries").also { root.appendChild(it) }
        if (findByTag("package").none { it["android:name"] == AICORE_PACKAGE }) {
            queries.appendChild(createElement("package").apply { this["android:name"] = AICORE_PACKAGE })
        }
    }

    val license = checkNotNull(SettingsAssistantResources::class.java.getResourceAsStream("/assistant/$LICENSE_ASSET")) {
        "Missing the bundled license text"
    }.use { it.readBytes() }
    files.write("assets/$LICENSE_ASSET", license)
}

/** Follows a change of the selected type, the model management action and the dynamic summary of the type row. */
fun PatchRuntime.reactToSettingsAssistant() {
    onChange(AssistantSettings.settingsAiSearchType) { AssistantEntry.onTypeChanged(activity) }
    onSummary(AssistantSettings.settingsAiSearchType) { returnValue(AssistantEntry.typeSummary()) }
    onAction(AssistantSettings.settingsAssistantManageModel) { AssistantEntry.manageModel(activity) }
}
