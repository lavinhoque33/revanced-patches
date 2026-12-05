/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches/pull/3847
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to Morphe contributions.
 * Modified by lavinhoque33, 2026-11-14
 * Modified by lavinhoque33, 2026-12-04
 */

package app.morphe.patches.youtube.shorts.skiplive

import app.morphe.extension.youtube.patches.bindings.SkipLiveShortsPatch
import app.morphe.patches.youtube.shorts.components.ReelPlaybackFingerprint
import app.morphe.patches.youtube.shorts.components.ReelPlaybackFingerprintMatch1
import app.morphe.patches.youtube.shorts.components.ReelPlaybackFingerprintMatch2
import app.morphe.patches.youtube.shorts.components.ReelPlaybackRepeatFingerprint
import app.morphe.patches.youtube.shorts.components.reelPlaybackRepeatFingerprint
import app.morphe.patches.youtube.utils.compatibility.Constants.COMPATIBILITY_YOUTUBE
import app.morphe.patches.youtube.utils.patch.PatchList.SKIP_LIVE_SHORTS
import app.morphe.patches.youtube.utils.playservice.is_20_16_or_greater
import app.morphe.patches.youtube.utils.playservice.versionCheckPatch
import app.morphe.patches.youtube.utils.settings.SettingsRows
import app.morphe.patches.youtube.utils.settings.settingsPatch
import app.morphe.patches.youtube.utils.settings.youtubeSettings
import app.morphe.patches.youtube.video.information.videoInformationPatch
import app.reseam.patch.ClassTarget
import app.reseam.patch.FieldTarget
import app.reseam.patch.MethodTarget
import app.reseam.patch.addMethod
import app.reseam.patch.before
import app.reseam.patch.dex.Opcode
import app.reseam.patch.dex.methodRef
import app.reseam.patch.dex.parameterTypes
import app.reseam.patch.klass
import app.reseam.patch.patch
import app.reseam.patch.point
import app.reseam.patch.points
import app.reseam.patch.types.MethodRef

private val rows = SettingsRows()

/** The user action that the app performs when a Short is swiped away: 3 is an advance by the user. */
private const val USER_ACTION_ADVANCE = 3

/**
 * Makes this Shorts player class implement [SkipLiveShortsPatch.ReelSequenceController]:
 * the method runs the user action [userAction] on the reel sequence controller [controllerCall] belongs to.
 *
 * @param controllerField The field of the reel sequence controller, or null if this class is the controller.
 */
private fun ClassTarget.addSkipToNextShort(
    userAction: MethodRef,
    controllerCall: MethodRef,
    controllerField: FieldTarget?,
) {
    classDef.addInterface(SkipLiveShortsPatch.ReelSequenceController.descriptor)

    addMethod("patch_skipToNextShort", "()V") {
        // Keep the action a user-initiated advance, as the app treats other actions as autoplay.
        // The only other arguments are null or false, such as the boolean that YouTube 21.45 adds.
        val arguments = userAction.parameterTypes.mapIndexed { index, type ->
            when {
                index == 0 -> int(USER_ACTION_ADVANCE)
                type.startsWith("L") || type.startsWith("[") -> nullObject
                else -> int(0)
            }
        }.toTypedArray()
        val action = newInstance(userAction.definingClass, userAction.proto, *arguments)

        val controller = if (controllerField != null) thisObject.field(controllerField) else thisObject
        val extraArguments = controllerCall.parameterTypes.drop(1).map { int(0) }.toTypedArray()
        controller.callVirtual(
            controllerCall.definingClass,
            controllerCall.name,
            controllerCall.proto,
            action,
            *extraArguments,
        )
        returnVoid()
    }
}

/** Hands the Shorts player to the extension each time the Shorts playback repeat behavior is read. */
private fun MethodTarget.handPlayerToExtension(playerField: FieldTarget?) {
    before {
        SkipLiveShortsPatch.setReelSequenceController(if (playerField != null) thisObject.field(playerField) else thisObject)
    }
}

/**
 * The Shorts player class has its own method to play the next Short, and is separate from
 * the class that reads the repeat behavior. Used by YouTube 20.16 and newer.
 */
private fun patchSeparateShortsPlayer() {
    // Skip to the next Short with the same user action the app uses for autoplay.
    val userAction = checkNotNull(ReelPlaybackFingerprintMatch1.instruction.methodRef)
    val controllerCall = checkNotNull(ReelPlaybackFingerprintMatch2.instruction.methodRef)

    // Newer versions keep the reel sequence controller in a field of the Shorts player.
    // Older versions use the Shorts player itself as the reel sequence controller.
    val controllerField = ReelPlaybackFingerprint.points {
        opcode(Opcode.IGET_OBJECT)
        field { owner(ReelPlaybackFingerprint.owner); type(controllerCall.definingClass) }
    }.all.firstOrNull()?.field("reel sequence controller field")

    klass(ReelPlaybackFingerprint.owner).addSkipToNextShort(userAction, controllerCall, controllerField)

    // Hand the Shorts player to extension code.
    val playerField = ReelPlaybackRepeatFingerprint.point {
        opcode(Opcode.IGET_OBJECT)
        field { owner(ReelPlaybackRepeatFingerprint.owner); type(ReelPlaybackFingerprint.owner) }
    }.field("Shorts player field")
    ReelPlaybackRepeatFingerprint.handPlayerToExtension(playerField)
}

/**
 * The class that reads the repeat behavior is also the Shorts player.
 * It keeps the reel sequence controller in a field, and performs the autoplay itself with a user action.
 * Used by YouTube versions before 20.16.
 */
private fun patchLegacyShortsPlayer() {
    val repeat = reelPlaybackRepeatFingerprint

    val userActionInit = repeat.point {
        invoke(Opcode.INVOKE_DIRECT) { name("<init>") }
        where { methodRef?.let { it.parameterTypes.size == 3 && it.parameterTypes.first() == "I" } == true }
    }
    val userAction = checkNotNull(userActionInit.instruction.methodRef)
    val controllerCall = checkNotNull(
        userActionInit.next {
            opcode(Opcode.INVOKE_VIRTUAL)
            where {
                methodRef?.let {
                    it.parameterTypes.size == 2 && it.parameterTypes[0] == userAction.definingClass &&
                        it.parameterTypes[1] == "Z"
                } == true
            }
        }.instruction.methodRef
    )
    val controllerField = repeat.point {
        opcode(Opcode.IGET_OBJECT)
        field { owner(repeat.owner); type(controllerCall.definingClass) }
    }.field("reel sequence controller field")

    klass(repeat.owner).addSkipToNextShort(userAction, controllerCall, controllerField)
    repeat.handPlayerToExtension(null)
}

@Suppress("unused")
val skipLiveShortsPatch = patch(SKIP_LIVE_SHORTS.title) {
    description(SKIP_LIVE_SHORTS.summary)
    compatibleWith(COMPATIBILITY_YOUTUBE)

    dependsOn(
        settingsPatch,
        versionCheckPatch,
        // Live streams are detected by the video information patch.
        videoInformationPatch,
    )

    settings(youtubeSettings) { rows.sections() }

    execute {
        if (is_20_16_or_greater) {
            patchSeparateShortsPlayer()
        } else {
            patchLegacyShortsPlayer()
        }

        rows.addPreference(arrayOf("SETTINGS: SKIP_LIVE_SHORTS"))
        SKIP_LIVE_SHORTS.markIncluded()
    }
}
