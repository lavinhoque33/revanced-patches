/*
 * Copyright 2026 Morphe.
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to this code.
 * Modified by lavinhoque33, 2026-12-04.
 * Modified by lavin33, 2026-12-04.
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
import app.reseam.patch.PointTarget
import app.reseam.patch.after
import app.reseam.patch.before
import app.reseam.patch.dex.AccessFlags
import app.reseam.patch.dex.Opcode
import app.reseam.patch.dex.invokeRegisters
import app.reseam.patch.dex.methodRef
import app.reseam.patch.dex.opcode
import app.reseam.patch.dex.regA
import app.reseam.patch.method
import app.reseam.patch.methods
import app.reseam.patch.patch
import app.reseam.patch.point
import app.reseam.patch.points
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

/**
 * The callbacks that seek by a fixed amount: the media session callback itself (21.49+, behind a feature flag),
 * and the player callback it delegates to. Each seek path passes its amount once, so every amount is replaced.
 */
private fun seekInsteadOfSkip(skip: MethodTarget, seek: MethodTarget) {
    val skipMethod = skip.method
    val seekRef = MethodRef(skipMethod.owner, seek.method.name, "()V")
    val callbackParent = checkNotNull(skipMethod.classDef.superclass)
    val relativeSeeks = methods("Media session relative seek ${seekRef.name}") {
        name(seekRef.name)
        exactFlags(AccessFlags.PUBLIC or AccessFlags.FINAL)
        returns("V")
        params()
        custom {
            classDef.superclass == callbackParent && instructions.any { it.opcode in wideConstants }
        }
    }

    val seekAmounts = relativeSeeks.all.flatMap { relativeSeek ->
        relativeSeek.points { where { opcode in wideConstants } }.all.filter(::isSeekAmount)
    }
    check(seekAmounts.isNotEmpty()) { "No media session callback seeks by a fixed amount" }

    seekAmounts.forEachIndexed { index, amount ->
        amount.captureAs("offset$index", "J").after {
            val offset = capture("offset$index")
            offset.assign(MediaNotificationControlsPatch.getSeekLength(offset))
        }
    }
    skip.before {
        whenTrue(MediaNotificationControlsPatch.seekInsteadOfSkip()) {
            thisObject.callVirtual(seekRef.definingClass, seekRef.name, seekRef.proto)
            returnVoid()
        }
    }
}

/**
 * A wide constant that is the first argument of the void seek call right after it. Other wide constants, such as
 * the feature flag that picks the seek path in 21.49+ and is read by a `(JZ)Z` flag check, are not seek amounts.
 */
private fun isSeekAmount(constant: PointTarget): Boolean {
    val register = constant.instruction.regA ?: return false
    val call = constant.method.method.instructions.drop(constant.index + 1).take(SEEK_CALL_DISTANCE)
        .firstOrNull { it.methodRef != null } ?: return false
    val proto = call.methodRef?.proto ?: return false

    return proto.startsWith("(J") && proto.endsWith(")V") && call.invokeRegisters?.getOrNull(1) == register
}

private const val SEEK_CALL_DISTANCE = 3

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
