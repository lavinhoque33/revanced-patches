/*
 * Copyright 2026 Morphe.
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to this code.
 * Modified by lavinhoque33, 2026-12-04.
 */

package app.morphe.patches.youtube.misc.medianotification

import app.morphe.extension.youtube.patches.bindings.MediaNotificationControlsPatch
import app.morphe.extension.youtube.settings.PlayerSettings
import app.morphe.extension.youtube.settings.PreferenceIcons
import app.morphe.extension.youtube.settings.YouTubeSettingsStrings
import app.morphe.patches.shared.exactFlags
import app.morphe.patches.shared.misc.media.MediaSessionSetPlaybackStateFingerprintMatch0
import app.morphe.patches.youtube.YouTubePatchStrings
import app.morphe.patches.youtube.utils.compatibility.Constants.COMPATIBILITY_YOUTUBE
import app.morphe.patches.youtube.utils.extension.sharedExtensionPatch
import app.morphe.patches.youtube.utils.settings.YouTubeSettingsPages
import app.morphe.patches.youtube.utils.settings.youtubeSettings
import app.reseam.patch.settings.whenEnabled
import app.reseam.patch.MethodTarget
import app.reseam.patch.after
import app.reseam.patch.before
import app.reseam.patch.dex.AccessFlags
import app.reseam.patch.dex.Opcode
import app.reseam.patch.dex.opcode
import app.reseam.patch.method
import app.reseam.patch.patch
import app.reseam.patch.point
import app.reseam.patch.settings.SettingsPage
import app.reseam.patch.settings.section
import app.reseam.patch.settings.enabledWhile
import app.reseam.patch.settings.onEnabled
import app.reseam.patch.types.MethodRef

private val notificationAction = method("Playback notification add action") {
    exactFlags(AccessFlags.PUBLIC or AccessFlags.FINAL)
    returns("V")
    paramCount(6)
    custom {
        parameterTypes[0].startsWith("L") &&
            parameterTypes.drop(1) == listOf("I", "I", "Landroid/app/PendingIntent;", "Ljava/util/List;", "Z")
    }
    calls(MethodRef("Landroid/content/Context;", "getText", "(I)Ljava/lang/CharSequence;"))
}

private fun mediaCallback(label: String) = method("Media session $label") {
    exactFlags(AccessFlags.PUBLIC or AccessFlags.FINAL)
    returns("V")
    params()
    strings(label)
}

private val skipNext = mediaCallback("onSkipToNext()")
private val skipPrevious = mediaCallback("onSkipToPrevious()")
private val fastForward = mediaCallback("onFastForward()")
private val rewind = mediaCallback("onRewind()")

private val wideConstants = setOf(
    Opcode.CONST_WIDE_16, Opcode.CONST_WIDE_32, Opcode.CONST_WIDE, Opcode.CONST_WIDE_HIGH16,
)

private fun seekInsteadOfSkip(skip: MethodTarget, seek: MethodTarget) {
    val skipMethod = skip.method
    val seekRef = MethodRef(skipMethod.owner, seek.method.name, "()V")
    val callbackParent = checkNotNull(skipMethod.classDef.superclass)
    val relativeSeek = method("Media session relative seek ${seekRef.name}") {
        name(seekRef.name)
        exactFlags(AccessFlags.PUBLIC or AccessFlags.FINAL)
        returns("V")
        params()
        custom {
            classDef.superclass == callbackParent && instructions.any { it.opcode in wideConstants }
        }
    }

    relativeSeek.point { where { opcode in wideConstants } }.captureAs("offset", "J").after {
        val offset = capture("offset")
        offset.assign(MediaNotificationControlsPatch.getSeekLength(offset))
    }
    skip.before {
        whenTrue(MediaNotificationControlsPatch.seekInsteadOfSkip()) {
            thisObject.callVirtual(seekRef.definingClass, seekRef.name, seekRef.proto)
            returnVoid()
        }
    }
}

private val mediaNotification = SettingsPage(
    "morphe_notification_media_screen", YouTubeSettingsStrings.pageMorpheNotificationMediaScreenTitle,
    parent = YouTubeSettingsPages.player, order = 14,
    summary = YouTubeSettingsStrings.pageMorpheNotificationMediaScreenSummary,
    icon = PreferenceIcons.icon("revanced_preference_screen_player_buttons"),
)

@Suppress("unused")
val mediaNotificationControlsPatch = patch(YouTubePatchStrings.mediaNotificationControls) {
    description(YouTubePatchStrings.mediaNotificationControlsDescription)
    compatibleWith(COMPATIBILITY_YOUTUBE)
    dependsOn(sharedExtensionPatch)
    settings(youtubeSettings, section(
        mediaNotification, YouTubeSettingsStrings.pageMorpheNotificationMediaScreenTitle,
        PlayerSettings.disableNotificationMediaSeekbar, PlayerSettings.hideNotificationMediaPrevNext,
        PlayerSettings.seekNotificationMediaPrevNext, PlayerSettings.seekNotificationMediaRewindLength,
        PlayerSettings.seekNotificationMediaFastForwardLength,
    ))

    execute {
        onEnabled(PlayerSettings.seekNotificationMediaPrevNext) {
            whenEnabled(PlayerSettings.hideNotificationMediaPrevNext) { returnFalse() }
            returnTrue()
        }
        enabledWhile(PlayerSettings.seekNotificationMediaRewindLength, PlayerSettings.seekNotificationMediaPrevNext)
        enabledWhile(PlayerSettings.seekNotificationMediaFastForwardLength, PlayerSettings.seekNotificationMediaPrevNext)

        MediaSessionSetPlaybackStateFingerprintMatch0.captureArgumentAs("state", 1).before {
            val state = capture("state")
            state.assign(MediaNotificationControlsPatch.changePlaybackState(state))
        }
        notificationAction.before {
            whenTrue(MediaNotificationControlsPatch.hideNotificationAction(param(2))) { returnVoid() }
        }
        seekInsteadOfSkip(skipNext, fastForward)
        seekInsteadOfSkip(skipPrevious, rewind)
    }
}
