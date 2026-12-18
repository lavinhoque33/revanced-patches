/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches/pull/3075
 *
 * Original hard forked code:
 * https://github.com/ReVanced/revanced-patches/commit/724e6d61b2ecd868c1a9a37d465a688e83a74799
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to Morphe contributions.
 * Modified by lavinhoque33, 2026-12-05.
 * Modified by lavin33, 2026-12-04.
 */

package app.morphe.patches.music.interaction.scrobbling

import app.morphe.extension.music.patches.scrobbling.bindings.ScrobblePatch
import app.morphe.extension.music.patches.scrobbling.bindings.ScrobblingExportOptIn
import app.morphe.extension.music.patches.scrobbling.bindings.ScrobblingAvailability
import app.morphe.extension.music.settings.MusicSettingsStrings
import app.morphe.extension.music.settings.ScrobblingSettings
import app.morphe.extension.music.settings.preference.bindings.LastFMAccountDialog
import app.morphe.extension.music.settings.preference.bindings.ListenBrainzAccountDialog
import app.morphe.patches.music.MusicPatchStrings
import app.morphe.patches.music.utils.compatibility.Constants.COMPATIBILITY_YOUTUBE_MUSIC
import app.morphe.patches.music.utils.extension.sharedExtensionPatch
import app.morphe.patches.music.utils.playservice.is_7_25_or_greater
import app.morphe.patches.music.utils.playservice.versionCheckPatch
import app.morphe.patches.music.utils.settings.CategoryType
import app.morphe.patches.music.utils.settings.SettingsRows
import app.morphe.patches.music.utils.settings.musicSettings
import app.morphe.patches.music.utils.settings.settingsPatch
import app.morphe.patches.shared.misc.media.MediaSessionSetMetadataFingerprintMatch0
import app.morphe.patches.shared.misc.media.MediaSessionSetPlaybackStateFingerprintMatch0
import app.morphe.patches.shared.misc.media.hookMediaSessionArgument
import app.morphe.patches.shared.morpheOrderPatch
import app.reseam.patch.ExtClass
import app.reseam.patch.PatchRuntime
import app.reseam.patch.after
import app.reseam.patch.before
import app.reseam.patch.invoke
import app.reseam.patch.patch
import app.reseam.patch.settings.StringRef
import app.reseam.patch.settings.enabledWhile
import app.reseam.patch.settings.onAction
import app.reseam.patch.settings.onEnabled
import app.reseam.patch.settings.onSummary

private const val LISTENBRAINZ_PREFIX = "morphe_music_listenbrainz_"
private const val LASTFM_PREFIX = "morphe_music_lastfm_"
private const val SCROBBLING_PREFIX = "morphe_music_scrobbling_"

private val rows = SettingsRows()

// The Reseam settings export to a file and as text.
private object SettingsTransfer : ExtClass("app.reseam.runtime.SettingsTransferKt") {
    val exportSettings by static("Landroid/app/Activity;", "Lapp/reseam/runtime/ReseamBundle;")
    val settingsAsText by static("Landroid/app/Activity;", "Lapp/reseam/runtime/ReseamBundle;")
}

@Suppress("unused")
val scrobblingPatch = patch(MusicPatchStrings.scrobbling) {
    description(MusicPatchStrings.scrobblingDescription)
    dependsOn(sharedExtensionPatch, settingsPatch, versionCheckPatch, morpheOrderPatch)

    compatibleWith(COMPATIBILITY_YOUTUBE_MUSIC)

    settings(musicSettings) { rows.sections() }

    execute {
        MediaSessionSetPlaybackStateFingerprintMatch0.hookMediaSessionArgument(ScrobblePatch.onSetPlaybackState)
        MediaSessionSetMetadataFingerprintMatch0.hookMediaSessionArgument(ScrobblePatch.onSetMetadata)

        val likesHooked = hookLikeClicks()

        addScrobblingRows(likesHooked)
        enableScrobblingRows()
        bindAccountRows()
        offerLoginsInExports()
    }
}

/** Exports leave the logins out; a prompt before the export lets the user include them. */
private fun PatchRuntime.offerLoginsInExports() {
    SettingsTransfer.exportSettings.target.before {
        whenTrue(ScrobblingExportOptIn.holdExport(param(0), param(1), bool(false))) { returnVoid() }
    }
    SettingsTransfer.settingsAsText.target.before {
        whenTrue(ScrobblingExportOptIn.holdExport(param(0), param(1), bool(true))) { returnVoid() }
    }
}

/**
 * Tells the extension which video a like, dislike or remove-like request is about, for Last.fm's
 * love-on-like. Without the request fields the likes are not mirrored, but scrobbling still works.
 * Returns whether the likes are hooked.
 */
private fun PatchRuntime.hookLikeClicks(): Boolean {
    // Music 6.20 loads the service name before its label instead of after it.
    val serviceName = if (is_7_25_or_greater) serviceNameField else legacyServiceNameField

    val targetType = runCatching {
        serviceName.ref
        likeEndpointTargetWrite.index
        videoIdField.owner
    }.onFailure {
        log.warn("Scrobbling: like requests were not found in this version, so \"Love liked tracks\" is skipped.")
    }.getOrNull() ?: return false

    // The parser keeps the like target in a field of itself, and reads the video id out of it.
    likeEndpointTargetWrite.captureArgumentAs("target", 1, targetType).after {
        ScrobblePatch.onLikeClicked(thisObject.field(serviceName), capture("target").field(videoIdField))
    }

    return true
}

private fun addScrobblingRows(likesHooked: Boolean) {
    fun add(title: StringRef, prefix: String, vararg names: String) =
        names.forEach { rows.add(CategoryType.SCROBBLING, "$prefix$it", title) }

    add(
        MusicSettingsStrings.sectionMorpheMusicListenbrainzTitle, LISTENBRAINZ_PREFIX,
        "enabled", "account", "now_playing", "min_song_duration", "delay_percent", "delay_seconds",
    )
    add(MusicSettingsStrings.sectionMorpheMusicLastfmTitle, LASTFM_PREFIX, "enabled", "account", "now_playing")
    if (likesHooked) add(MusicSettingsStrings.sectionMorpheMusicLastfmTitle, LASTFM_PREFIX, "love_on_like")
    add(
        MusicSettingsStrings.sectionMorpheMusicLastfmTitle, LASTFM_PREFIX,
        "min_song_duration", "delay_percent", "delay_seconds",
    )
    add(
        MusicSettingsStrings.sectionMorpheSettingsMusicScrobblingMetadataTitle, SCROBBLING_PREFIX,
        "metadata_cleanup", "custom_regex", "parse_title", "guess_album",
    )
    add(MusicSettingsStrings.sectionMorpheMusicCrossfadeAboutTitle, SCROBBLING_PREFIX, "about")

    // The dialogs of the account rows change these, and no row shows them.
    rows.store(
        ScrobblingSettings.listenbrainzToken,
        ScrobblingSettings.lastfmSessionKey,
        ScrobblingSettings.lastfmUsername,
    )
}

/** A service's rows take changes while that service is on, the metadata rows while either is. */
private fun enableScrobblingRows() {
    with(ScrobblingSettings) {
        listOf(listenbrainzAccount, listenbrainzNowPlaying, listenbrainzMinSongDuration, listenbrainzDelayPercent,
            listenbrainzDelaySeconds).forEach { enabledWhile(it, listenbrainzEnabled) }
        listOf(lastfmAccount, lastfmNowPlaying, lastfmLoveOnLike, lastfmMinSongDuration, lastfmDelayPercent,
            lastfmDelaySeconds).forEach { enabledWhile(it, lastfmEnabled) }

        listOf(scrobblingMetadataCleanup, scrobblingParseTitle, scrobblingGuessAlbum).forEach {
            onEnabled(it) { returnValue(ScrobblingAvailability.isMetadataEnabled()) }
        }
        onEnabled(scrobblingCustomRegex) { returnValue(ScrobblingAvailability.isCustomRegexEnabled()) }
    }
}

private fun bindAccountRows() {
    onAction(ScrobblingSettings.lastfmAccount) { LastFMAccountDialog.show(activity) }
    onSummary(ScrobblingSettings.lastfmAccount) { returnValue(LastFMAccountDialog.summary()) }

    onAction(ScrobblingSettings.listenbrainzAccount) { ListenBrainzAccountDialog.show(activity) }
    onSummary(ScrobblingSettings.listenbrainzAccount) { returnValue(ListenBrainzAccountDialog.summary()) }
}
