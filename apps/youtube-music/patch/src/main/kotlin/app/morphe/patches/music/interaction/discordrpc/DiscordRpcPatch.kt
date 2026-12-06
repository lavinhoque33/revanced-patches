/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches/pull/5609
 * https://github.com/MorpheApp/morphe-patches/pull/5671
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to this code.
 *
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
import app.reseam.patch.patch
import app.reseam.patch.settings.enabledWhile
import app.reseam.patch.settings.onAction
import app.reseam.patch.settings.onChange
import app.reseam.patch.settings.onEnabled
import app.reseam.patch.settings.onSummary

private const val EXTENSION_PACKAGE = "app.morphe.extension.music.patches.discordrpc"
private const val LOGIN_ACTIVITY_CLASS_NAME = "$EXTENSION_PACKAGE.DiscordLoginActivity"
private const val LOGIN_REDIRECT_ACTIVITY_CLASS_NAME = "$EXTENSION_PACKAGE.DiscordLoginRedirectActivity"

/**
 * The redirect of the Discord login page. These must match the redirect URI that the Discord application
 * allows, which DiscordApplication.java in the extension holds as well.
 */
private const val REDIRECT_SCHEME = "morphediscord"
private const val REDIRECT_HOST = "oauth2"
private const val REDIRECT_PATH = "/callback"

private const val DISCORD_PACKAGE = "com.discord"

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

/**
 * Observes the playing track for Discord Rich Presence.
 *
 * The presence can go through the Discord app or through a login of the user, and both need what
 * [discordRpcLoginPatch] adds: the manifest entries and every row of the settings page. A mount build, which does not
 * change the manifest, therefore has no Discord page, and these observers stay inert there while the enable switch
 * keeps its default of off.
 */
@Suppress("unused")
val discordRpcPatch = patch(MusicPatchStrings.discordRichPresence) {
    description(MusicPatchStrings.discordRichPresenceDescription)
    dependsOn(sharedExtensionPatch, settingsPatch, videoInformationPatch, morpheOrderPatch)
    compatibleWith(COMPATIBILITY_YOUTUBE_MUSIC)

    execute {
        MediaSessionSetMetadataFingerprintMatch0.hookMediaSessionArgument(DiscordRpcPatch.onSetMetadata)
        MediaSessionSetPlaybackStateFingerprintMatch0.hookMediaSessionArgument(DiscordRpcPatch.onSetPlaybackState)
    }
}

/**
 * Install-only: the mount engine leaves out patches that change the manifest, and with it the Discord page. Adds the
 * login of the Discord account, its redirect, the visibility of the Discord app, and every row of the settings page.
 */
@Suppress("unused")
val discordRpcLoginPatch = patch(MusicPatchStrings.discordRichPresenceLogin) {
    description(MusicPatchStrings.discordRichPresenceLoginDescription)
    dependsOn(discordRpcPatch)
    compatibleWith(COMPATIBILITY_YOUTUBE_MUSIC)

    settings(musicSettings) { rows.sections() }

    execute {
        manifest.edit {
            // Since Android 11, the Discord app and its RPC service are only visible if declared.
            val queries = findByTag("queries")
            val discordDeclared = queries.flatMap { it.children }
                .any { it.tag == "package" && it["android:name"] == DISCORD_PACKAGE }
            if (!discordDeclared) {
                val discord = createElement("package").apply { this["android:name"] = DISCORD_PACKAGE }
                queries.firstOrNull()?.appendChild(discord) ?: root.insertBefore(
                    createElement("queries").apply { appendChild(discord) },
                    findByTag("application").single(),
                )
            }

            val application = findByTag("application").single()

            // Opens the Discord login page in the browser, and stays below it.
            application.appendChild(createElement("activity").apply {
                this["android:name"] = LOGIN_ACTIVITY_CLASS_NAME
                this["android:exported"] = "false"
                this["android:excludeFromRecents"] = "true"
                this["android:theme"] = "@android:style/Theme.Translucent.NoTitleBar"
            })

            // Receives the redirect of the Discord login page.
            application.appendChild(createElement("activity").apply {
                this["android:name"] = LOGIN_REDIRECT_ACTIVITY_CLASS_NAME
                this["android:exported"] = "true"
                this["android:excludeFromRecents"] = "true"
                this["android:noHistory"] = "true"
                // The activity finishes before it is shown.
                this["android:theme"] = "@android:style/Theme.NoDisplay"
                appendChild(createElement("intent-filter").apply {
                    appendChild(createElement("action").apply {
                        this["android:name"] = "android.intent.action.VIEW"
                    })
                    appendChild(createElement("category").apply {
                        this["android:name"] = "android.intent.category.DEFAULT"
                    })
                    appendChild(createElement("category").apply {
                        this["android:name"] = "android.intent.category.BROWSABLE"
                    })
                    appendChild(createElement("data").apply {
                        this["android:scheme"] = REDIRECT_SCHEME
                        this["android:host"] = REDIRECT_HOST
                        this["android:path"] = REDIRECT_PATH
                    })
                })
            })
        }

        addDiscordRows()
        reactToSettings()
    }
}
