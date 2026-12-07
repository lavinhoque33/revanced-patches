/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches
 * See NOTICE for the GPLv3 Section 7 terms that apply to this code.
 * Modified by lavinhoque33, 2026-12-04.
 */

package app.morphe.patches.youtube.video.delay

import app.morphe.extension.youtube.patches.bindings.VideoDelayPatch
import app.morphe.extension.youtube.videoplayer.bindings.VideoDelayDialogButton
import app.morphe.patches.shared.copyResources
import app.morphe.patches.youtube.YouTubePatchStrings
import app.morphe.patches.youtube.general.downloads.videoFlyoutMenuHookPatch
import app.morphe.patches.youtube.utils.compatibility.Constants.COMPATIBILITY_YOUTUBE
import app.morphe.patches.youtube.utils.extension.sharedExtensionPatch
import app.morphe.patches.youtube.utils.playercontrols.addTopControl
import app.morphe.patches.youtube.utils.playercontrols.injectControl
import app.morphe.patches.youtube.utils.playercontrols.playerControlsPatch
import app.morphe.patches.youtube.utils.settings.SettingsRows
import app.morphe.patches.youtube.utils.settings.settingsPatch
import app.morphe.patches.youtube.utils.settings.youtubeSettings
import app.reseam.patch.before
import app.reseam.patch.classTarget
import app.reseam.patch.dex.AccessFlags
import app.reseam.patch.dex.Opcode
import app.reseam.patch.method
import app.reseam.patch.methods
import app.reseam.patch.patch
import app.reseam.patch.point
import app.reseam.patch.replace

private const val ACTION = "app.morphe.extension.youtube.SET_VIDEO_DELAY"
private const val RECEIVER = "app.morphe.extension.youtube.patches.VideoDelayReceiver"
private const val CONTROLS = "youtube/videodelaybutton"
private const val BUTTON = "@+id/morphe_video_delay_button"
private val rows = SettingsRows()

private fun rendererPosition(tag: String) = method("$tag clock position") {
    inClass(classTarget("$tag clock class") {
        val owner = methods("$tag renderer log") {
            strings(tag)
            custom { classDef.superclass != "Ljava/lang/Object;" }
        }.all.map { it.owner }.distinct().single()
        checkNotNull(bytecode.findClass(owner))
    })
    flags(AccessFlags.PUBLIC)
    params()
    returns("J")
    opcode(Opcode.IGET, Opcode.CONST_4, Opcode.IF_NE, Opcode.INVOKE_DIRECT, Opcode.IGET_WIDE, Opcode.RETURN_WIDE)
}

@Suppress("unused")
val videoDelayPatch = patch(YouTubePatchStrings.videoDelay) {
    description(YouTubePatchStrings.videoDelayDescription)
    compatibleWith(COMPATIBILITY_YOUTUBE)
    dependsOn(sharedExtensionPatch, settingsPatch, playerControlsPatch, videoFlyoutMenuHookPatch)
    settings(youtubeSettings) { rows.sections() }

    execute {
        rows.addPreference(arrayOf("PREFERENCE_SCREEN: VIDEO", "SETTINGS: VIDEO_DELAY"))
        resources.copyResources(CONTROLS, "drawable", "morphe_video_delay_button.xml", "morphe_video_delay_button_bold.xml")
        injectControl(
            VideoDelayDialogButton.initializeButton,
            VideoDelayDialogButton.setVisibility,
            VideoDelayDialogButton.setVisibilityImmediate,
            VideoDelayDialogButton.setVisibilityNegatedImmediate,
        )
        for (tag in listOf("MediaCodecAudioRenderer", "DecoderAudioRenderer")) {
            rendererPosition(tag).point { opcode(Opcode.RETURN_WIDE) }.captureAs("position", "J").before {
                capture("position").assign(VideoDelayPatch.delayPositionUs(capture("position")))
            }
        }
        VideoDelayPatch.isPatchIncluded.target.replace { returnTrue() }
    }
    afterDependents { addTopControl(CONTROLS, BUTTON, BUTTON) }
}

/** Install-only: the mount engine excludes manifest changes without disabling delay itself. */
@Suppress("unused")
val videoDelayAutomationPatch = patch(YouTubePatchStrings.videoDelayAutomation) {
    description(YouTubePatchStrings.videoDelayAutomationDescription)
    compatibleWith(COMPATIBILITY_YOUTUBE)
    dependsOn(videoDelayPatch)
    execute {
        manifest.edit {
            findByTag("application").single().appendChild(createElement("receiver").apply {
                this["android:name"] = RECEIVER
                this["android:exported"] = "true"
                appendChild(createElement("intent-filter").apply {
                    appendChild(createElement("action").apply { this["android:name"] = ACTION })
                })
            })
        }
    }
}
