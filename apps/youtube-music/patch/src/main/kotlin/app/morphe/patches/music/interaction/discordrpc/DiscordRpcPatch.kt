/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches/pull/5609
 * https://github.com/MorpheApp/morphe-patches/pull/5671
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to this code.
 *
 * Modified by lavinhoque33, 2026-12-04.
 * Modified by lavin33, 2026-12-04.
 * Written by lavinhoque33, 2026-12-05.
 */

package app.morphe.patches.music.interaction.discordrpc

import app.morphe.extension.music.patches.discordrpc.bindings.DiscordRpcPatch
import app.morphe.extension.music.settings.DiscordSettings
import app.morphe.extension.music.settings.MusicSettingsStrings
import app.morphe.extension.music.settings.preference.bindings.DiscordAccount
import app.morphe.patches.music.MusicPatchStrings
import app.morphe.patches.music.utils.compatibility.Constants.COMPATIBILITY_YOUTUBE_MUSIC
import app.morphe.patches.music.utils.extension.sharedExtensionPatch
import app.morphe.patches.music.utils.settings.CategoryType
import app.morphe.patches.music.utils.settings.SettingsRows
import app.morphe.patches.music.utils.settings.musicSettings
import app.morphe.patches.music.utils.settings.settingsPatch
import app.morphe.patches.music.video.information.videoInformationPatch
import app.morphe.patches.shared.misc.media.MediaSessionSetMetadataFingerprintMatch0
import app.morphe.patches.shared.misc.media.MediaSessionSetPlaybackStateFingerprintMatch0
import app.morphe.patches.shared.misc.media.hookMediaSessionArgument
import app.morphe.patches.shared.morpheOrderPatch
import app.reseam.patch.PatchRuntime
import app.reseam.patch.alwaysReturn
import app.reseam.patch.patch
import app.reseam.patch.settings.enabledWhile
import app.reseam.patch.settings.onAction
import app.reseam.patch.settings.onChange
import app.reseam.patch.settings.onEnabled
import app.reseam.patch.settings.onSummary

private val rows = SettingsRows()

/** The rows of the Display and Text sections depend on the enable switch. */
private val rowsOfEnableSwitch = listOf(
    DiscordSettings.discordRpcShowTimestamps,
    DiscordSettings.discordRpcShowAlbum,
    DiscordSettings.discordRpcShowButtons,
    DiscordSettings.discordRpcHideWhenPaused,
    DiscordSettings.discordRpcMetadataCleanup,
    DiscordSettings.discordRpcActivityName,
    DiscordSettings.discordRpcDetailsTemplate,
    DiscordSettings.discordRpcStateTemplate,
)

/** Every setting the presence shows, so a change shows or removes the presence at once. */
private val presenceSettings = listOf(
    DiscordSettings.discordRpcEnabled,
    DiscordSettings.discordRpcShowTimestamps,
    DiscordSettings.discordRpcShowAlbum,
    DiscordSettings.discordRpcShowButtons,
    DiscordSettings.discordRpcHideWhenPaused,
    DiscordSettings.discordRpcMetadataCleanup,
    DiscordSettings.discordRpcActivityName,
    DiscordSettings.discordRpcDetailsTemplate,
    DiscordSettings.discordRpcStateTemplate,
    DiscordSettings.discordRpcButtonLabel,
)

private fun addDiscordRows() {
    val display = MusicSettingsStrings.sectionMorpheMusicDiscordRpcDisplayTitle
    val text = MusicSettingsStrings.sectionMorpheMusicDiscordRpcTextTitle
    val about = MusicSettingsStrings.sectionMorpheMusicCrossfadeAboutTitle

    rows.add(CategoryType.DISCORD_RPC, "morphe_music_discord_rpc_enabled")
    // The account row does not depend on the enable switch, so the user can log in before turning it on.
    rows.add(CategoryType.DISCORD_RPC, "morphe_music_discord_rpc_account")
    for (key in listOf("show_timestamps", "show_album", "show_buttons", "hide_when_paused", "metadata_cleanup")) {
        rows.add(CategoryType.DISCORD_RPC, "morphe_music_discord_rpc_$key", display)
    }
    for (key in listOf("activity_name", "details_template", "state_template", "button_label")) {
        rows.add(CategoryType.DISCORD_RPC, "morphe_music_discord_rpc_$key", text)
    }
    rows.add(CategoryType.DISCORD_RPC, "morphe_music_discord_rpc_about", about)
}

/** A row follows the enable switch, and a change of a setting shows or removes the presence at once. */
private fun PatchRuntime.reactToSettings() {
    rowsOfEnableSwitch.forEach { enabledWhile(it, DiscordSettings.discordRpcEnabled) }
    onEnabled(DiscordSettings.discordRpcButtonLabel) { returnValue(DiscordRpcPatch.isButtonLabelEnabled()) }
    presenceSettings.forEach { setting -> onChange(setting) { DiscordRpcPatch.onSettingsChanged() } }
    onAction(DiscordSettings.discordRpcAccount) { DiscordAccount.show(activity) }
    onSummary(DiscordSettings.discordRpcAccount) { returnValue(DiscordAccount.summary()) }
}

@Suppress("unused")
val discordRpcPatch = patch(MusicPatchStrings.discordRichPresence) {
    description(MusicPatchStrings.discordRichPresenceDescription)
    dependsOn(sharedExtensionPatch, settingsPatch, videoInformationPatch, morpheOrderPatch)
    compatibleWith(COMPATIBILITY_YOUTUBE_MUSIC)

    settings(musicSettings) { rows.sections() }

    execute {
        addDiscordRows()
        reactToSettings()
        DiscordRpcPatch.isPatchIncluded.target.alwaysReturn(true)
    }

    afterDependents {
        MediaSessionSetMetadataFingerprintMatch0.hookMediaSessionArgument(DiscordRpcPatch.onSetMetadata)
        MediaSessionSetPlaybackStateFingerprintMatch0.hookMediaSessionArgument(DiscordRpcPatch.onSetPlaybackState)
    }
}

private const val DISCORD_PACKAGE = "com.discord"

/**
 * Install-only: since Android 11 the Discord app and its RPC service are only visible to an app that declares
 * them, which needs a new manifest entry. A mounted app keeps the manifest of the installed app, so the entry
 * lives in its own leaf and the presence itself still works in a mount build.
 */
@Suppress("unused")
val discordAppVisibilityPatch = patch(MusicPatchStrings.discordAppVisibility) {
    description(MusicPatchStrings.discordAppVisibilityDescription)
    compatibleWith(COMPATIBILITY_YOUTUBE_MUSIC)
    dependsOn(discordRpcPatch)

    execute {
        manifest.edit {
            val queries = findByTag("queries").firstOrNull()
                ?: createElement("queries").also { root.appendChild(it) }
            val declared = findByTag("package").any { it["android:name"] == DISCORD_PACKAGE }
            if (!declared) {
                queries.appendChild(createElement("package").apply { this["android:name"] = DISCORD_PACKAGE })
            }
        }
    }
}
