// Modified by lavin33, 2026-12-04.

package app.morphe.patches.youtube.utils.flyoutmenu

import app.morphe.extension.youtube.utils.bindings.VideoUtils
import app.morphe.extension.youtube.utils.bindings.VideoUtilsActions
import app.morphe.patches.shared.hookConstructors
import app.morphe.patches.youtube.utils.compatibility.Constants.COMPATIBILITY_YOUTUBE
import app.morphe.patches.youtube.utils.playbackRateBottomSheetBuilderFingerprint
import app.morphe.patches.youtube.utils.resourceid.sharedResourceIdPatch
import app.reseam.patch.classTarget
import app.reseam.patch.dex.methodRef
import app.reseam.patch.patch

private const val BLOCKS_CLIENT = "Lcom/google/android/libraries/blocks/runtime/BaseClient;"

val flyoutMenuHookPatch = patch {
    compatibleWith(COMPATIBILITY_YOUTUBE)

    dependsOn(sharedResourceIdPatch)

    execute {
        val playbackRateBottomSheetClass = playbackRateBottomSheetBuilderFingerprint.owner
        VideoUtilsActions.showPlaybackSpeedFlyoutMenu.implement {
            param(0).cast(playbackRateBottomSheetClass).call(playbackRateBottomSheetBuilderFingerprint)
            returnVoid()
        }
        // The Blocks builder is not the old local list. Called from a shortcut without the stock menu's model,
        // it shows an empty sheet, so it is not captured and the extension shows its own list of speeds.
        val needsBlocksModel = playbackRateBottomSheetBuilderFingerprint.method.instructions.any {
            it.methodRef?.definingClass == BLOCKS_CLIENT
        }
        if (!needsBlocksModel) {
            classTarget("playbackRateBottomSheetClass") { playbackRateBottomSheetBuilderFingerprint.method.classDef }
                .hookConstructors(VideoUtils.setPlaybackRateBottomSheetClass)
        }

        val videoQualityBottomSheetClass = videoQualityBottomSheetClassFingerprint.owner
        VideoUtilsActions.showVideoQualityFlyoutMenu.implement {
            param(0).cast(videoQualityBottomSheetClass).call(videoQualityBottomSheetClassFingerprint, bool(true))
            returnVoid()
        }
        classTarget("videoQualityBottomSheetClass") { videoQualityBottomSheetClassFingerprint.method.classDef }
            .hookConstructors(VideoUtils.setVideoQualityBottomSheetClass)
    }
}
