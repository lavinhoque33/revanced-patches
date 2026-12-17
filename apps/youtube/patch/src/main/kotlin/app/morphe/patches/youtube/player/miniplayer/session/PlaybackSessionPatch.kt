/*
 * Copyright (C) 2026 lavinhoque33
 *
 * Licensed under the GNU General Public License v3.0.
 * Written by lavinhoque33, 2026-12-11.
 * Modified by lavin33, 2026-12-04.
 *
 * Ported from Morphe's "Continue watching on startup":
 * Copyright 2026 Morphe. https://github.com/MorpheApp/morphe-patches/pull/5436
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to this code.
 */

package app.morphe.patches.youtube.player.miniplayer.session

import app.morphe.extension.youtube.patches.player.session.bindings.PlaybackSessionPatch
import app.morphe.patches.shared.addInMorpheOrder
import app.morphe.patches.shared.exactFlags
import app.morphe.patches.shared.misc.media.MediaSessionSetMetadataFingerprint
import app.morphe.patches.shared.misc.media.MediaSessionSetMetadataFingerprintMatch0
import app.morphe.patches.shared.morpheOrderPatch
import app.morphe.patches.shared.paramsLike
import app.morphe.patches.youtube.player.fullscreen.openVideosFullscreenHookPatch
import app.morphe.patches.youtube.player.miniplayer.startup.resumingMiniplayerHookPatch
import app.morphe.patches.youtube.shared.YouTubeActivityOnCreateFingerprint
import app.morphe.patches.youtube.utils.auth.authHookPatch
import app.morphe.patches.youtube.utils.auth.watchedAccountHookInstalled
import app.morphe.patches.youtube.utils.commandrouter.commandRouterHookInstalled
import app.morphe.patches.youtube.utils.commandrouter.commandRouterHookPatch
import app.morphe.patches.youtube.utils.compatibility.Constants.COMPATIBILITY_YOUTUBE
import app.morphe.patches.youtube.utils.extension.sharedExtensionPatch
import app.morphe.patches.youtube.utils.patch.PatchList.RESTORE_PLAYBACK_SESSION
import app.morphe.patches.youtube.utils.playertype.PlayerTypeEnumFingerprint
import app.morphe.patches.youtube.utils.playertype.playerTypeHookPatch
import app.morphe.patches.youtube.utils.playservice.is_21_30_or_greater
import app.morphe.patches.youtube.utils.playservice.is_21_41_or_greater
import app.morphe.patches.youtube.utils.playservice.versionCheckPatch
import app.morphe.patches.youtube.utils.settings.SettingsRows
import app.morphe.patches.youtube.utils.settings.settingsPatch
import app.morphe.patches.youtube.utils.settings.youtubeSettings
import app.morphe.patches.youtube.video.information.playerStatusHook
import app.morphe.patches.youtube.video.information.videoInformationPatch
import app.morphe.patches.youtube.video.information.videoTimeHook
import app.morphe.patches.youtube.video.playbackstart.playbackStartDescriptorPatch
import app.morphe.patches.youtube.video.playbackstart.playbackStartVideoIdReference
import app.reseam.patch.MethodTarget
import app.reseam.patch.PatchRuntime
import app.reseam.patch.PointTarget
import app.reseam.patch.addMethod
import app.reseam.patch.alwaysReturn
import app.reseam.patch.after
import app.reseam.patch.before
import app.reseam.patch.dex.AccessFlags
import app.reseam.patch.dex.Opcode
import app.reseam.patch.methods
import app.reseam.patch.patch
import app.reseam.patch.point

private const val MUTATOR_KEY = "PLAYBACK_START_DESCRIPTOR_MUTATOR"
private const val EXTENSION_DESCRIPTOR_INTERFACE =
    $$"Lapp/morphe/extension/youtube/patches/player/session/PlaybackSessionPatch$Descriptor;"

private val rows = SettingsRows()

/**
 * Saves the watch session and opens it again, paused, in the miniplayer when the app starts.
 *
 * Needs the descriptor of YouTube 21.30+. Older versions only get a warning, with no setting.
 */
@Suppress("unused")
val playbackSessionPatch = patch(RESTORE_PLAYBACK_SESSION.title) {
    description(RESTORE_PLAYBACK_SESSION.summary)
    compatibleWith(COMPATIBILITY_YOUTUBE)

    dependsOn(
        sharedExtensionPatch,
        settingsPatch,
        versionCheckPatch,
        morpheOrderPatch,
        commandRouterHookPatch,
        authHookPatch,
        videoInformationPatch,
        playbackStartDescriptorPatch,
        playerTypeHookPatch,
        openVideosFullscreenHookPatch,
        resumingMiniplayerHookPatch,
    )

    settings(youtubeSettings) { rows.sections() }

    execute {
        if (!is_21_30_or_greater) {
            log.warn("Continue watching on startup requires YouTube 21.30 or newer.")
            return@execute
        }
        if (!commandRouterHookInstalled || !watchedAccountHookInstalled) {
            log.warn("Continue watching on startup is unavailable: the command router or the account is not hooked.")
            return@execute
        }

        // Everything that is required is looked up before anything is changed.
        val startPaused = PlaybackStartDescriptorStartPausedFingerprint.all.singleOrNull()
        val startPosition = PlaybackStartDescriptorStartPositionFingerprint.all.singleOrNull()
        val descriptorRead = watchDescriptorRead()
        if (startPaused == null || startPosition == null) {
            log.warn("Continue watching on startup is unavailable: the playback start descriptor was not found.")
            return@execute
        }
        if (descriptorRead == null) {
            log.warn("Continue watching on startup is unavailable: the watch command descriptor was not found.")
            return@execute
        }

        addDescriptorBridges(startPaused, startPosition)

        // The descriptor of the command is passed on only if the session lets it. Other patches add code before
        // the string key of the mutator, and match the descriptor and the string one after the other, so the code
        // goes after the string. The descriptor is changed in place, so its register is left as it is.
        descriptorRead.captureAs("descriptor").next { string(MUTATOR_KEY) }.after {
            whenNull(PlaybackSessionPatch.prepareWatchDescriptor(capture("descriptor"), param(1))) { returnVoid() }
        }

        addInMorpheOrder(YouTubeActivityOnCreateFingerprint, PlaybackSessionPatch.initialize) {
            YouTubeActivityOnCreateFingerprint.before { PlaybackSessionPatch.initialize(thisObject, param(0)) }
        }

        // Without the view of the watch player, a player that the previous task left behind is not told
        // from the player of this start, so the restore waits for it until it gives up.
        val playerView = watchPlayerViewTypeUpdate()
        if (playerView != null) {
            playerView.before { PlaybackSessionPatch.observeWatchPlayer(thisObject) }
        } else {
            log.warn("Continue watching on startup could not find the watch player view.")
        }

        // Expanding the miniplayer plays the restored video. Without the media session, play is left to the user.
        // After the call, as the patches that change the metadata expect the call where it is.
        if (runCatching { MediaSessionSetMetadataFingerprint.method }.isSuccess) {
            MediaSessionSetMetadataFingerprintMatch0.captureArgumentAs("session", 0).after {
                PlaybackSessionPatch.attachMediaSession(capture("session"))
            }
        } else {
            log.warn("Continue watching on startup could not find the media session: tap play after expanding.")
        }

        videoTimeHook(PlaybackSessionPatch.videoTimeChanged)
        playerStatusHook(PlaybackSessionPatch.onPlayerStatus)

        PlaybackSessionPatch.isPatchIncluded.target.alwaysReturn(true)

        rows.addPreference(
            arrayOf(
                "PREFERENCE_SCREEN: PLAYER",
                "SETTINGS: MINIPLAYER_COMPONENTS",
                "SETTINGS: MINIPLAYER_RESTORE_SESSION"
            )
        )
        RESTORE_PLAYBACK_SESSION.markIncluded()
    }
}

/**
 * The descriptor the watch command gets from a getter that returns the descriptor type, right before the string key
 * of its mutator.
 */
private fun PatchRuntime.watchDescriptorRead(): PointTarget? {
    val descriptorType = playbackStartDescriptorClass.descriptor
    val intent = methods("Open video from an element command") {
        exactFlags(AccessFlags.PUBLIC or AccessFlags.FINAL)
        paramsLike("L", "Ljava/util/Map;")
        returns("V")
        strings(MUTATOR_KEY, "force_fullscreen", "VideoPresenterConstants.VIDEO_THUMBNAIL_BITMAP_KEY")
    }.all.singleOrNull() ?: return null

    return runCatching {
        intent.point { invokeVirtual { params(); returns(descriptorType) } }
            .next { opcode(Opcode.MOVE_RESULT_OBJECT) }
            .also { it.next { string(MUTATOR_KEY) }.index }
    }.getOrNull()
}

/** Implements the session's descriptor interface with the descriptor's own video id, start paused and position. */
private fun addDescriptorBridges(startPaused: MethodTarget, startPosition: MethodTarget) {
    val videoId = playbackStartVideoIdReference

    playbackStartDescriptorClass.classDef.addInterface(EXTENSION_DESCRIPTOR_INTERFACE)
    playbackStartDescriptorClass.addMethod("patch_sessionVideoId", "()Ljava/lang/String;") {
        returnValue(thisObject.callVirtual(videoId.definingClass, videoId.name, videoId.proto))
    }
    playbackStartDescriptorClass.addMethod("patch_startSessionPaused", "()V") {
        thisObject.call(startPaused)
        returnVoid()
    }
    playbackStartDescriptorClass.addMethod("patch_setSessionPosition", "(J)V") {
        thisObject.call(startPosition, param(0))
        returnVoid()
    }
}

/**
 * The method of the watch player view that gets the new player type: the overlays layout up to YouTube 21.40, and
 * the player view from 21.41.
 */
private fun PatchRuntime.watchPlayerViewTypeUpdate(): MethodTarget? {
    val playerType = PlayerTypeEnumFingerprint.descriptor

    return methods("Watch player view type update") {
        exactFlags(AccessFlags.PUBLIC or AccessFlags.FINAL)
        returns("V")
        params(playerType)
        if (is_21_41_or_greater) {
            custom { owner == "Lcom/google/android/apps/youtube/app/player/YouTubePlayerViewNotForReflection;" }
        } else {
            custom { owner.endsWith("/YouTubePlayerOverlaysLayout;") }
        }
    }.all.singleOrNull()
}
