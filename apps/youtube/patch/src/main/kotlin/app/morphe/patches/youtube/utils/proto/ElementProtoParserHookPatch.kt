// Modified by lavinhoque33, 2026-12-05.
// Modified by lavinhoque33, 2026-12-04.
// Modified by lavin33, 2026-12-04.

/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches
 *
 * See the included NOTICE file for GPLv3 §7(b) and §7(c) terms that apply to Morphe contributions.
 */
package app.morphe.patches.youtube.utils.proto

import app.morphe.extension.youtube.patches.bindings.PostImageDownloadPatch
import app.morphe.extension.youtube.patches.bindings.VideoActionBarLayoutPatch
import app.morphe.extension.youtube.patches.components.bindings.ActionButtonsFilter
import app.morphe.extension.youtube.patches.bindings.UnwatchedChannelButton
import app.morphe.extension.youtube.patches.components.bindings.AdsFilter
import app.morphe.extension.youtube.patches.components.bindings.ChannelGridReflow
import app.morphe.extension.youtube.patches.components.bindings.CommentsFilter
import app.morphe.extension.youtube.patches.components.bindings.FeedComponentsFilter
import app.morphe.extension.youtube.patches.components.bindings.LayoutComponentsFilter
import app.morphe.extension.youtube.patches.components.bindings.LegacyElementFilter
import app.morphe.extension.youtube.patches.components.bindings.LegacyGridReflow
import app.morphe.extension.youtube.patches.components.bindings.WatchedVideoFilter
import app.morphe.extension.youtube.patches.feed.bindings.ChannelHeaderLayoutPatch
import app.morphe.extension.youtube.patches.feed.bindings.FeedCardLayoutPatch
import app.morphe.extension.youtube.patches.feed.bindings.HomeFeedChannelNamesPatch
import app.morphe.extension.youtube.patches.originaltitles.bindings.RestoreOriginalTitlesPatch
import app.morphe.extension.youtube.patches.player.bindings.PlayerPatch
import app.morphe.extension.youtube.patches.queue.bindings.ThumbnailQueuePatch
import app.morphe.extension.youtube.patches.utils.bindings.FeedVideoCards
import app.morphe.extension.youtube.patches.utils.bindings.ReturnYouTubeDislikeVideoDetailsPatch
import app.morphe.extension.youtube.patches.video.bindings.AdvancedVideoQualityMenuPatch
import app.morphe.patches.shared.inMorpheOrder
import app.morphe.patches.shared.misc.fix.proto.fixProtoLibraryPatch
import app.morphe.patches.youtube.utils.extension.sharedExtensionPatch
import app.reseam.patch.ExtMethod
import app.reseam.patch.RunList
import app.reseam.patch.dex.AccessFlags
import app.reseam.patch.dex.isSet
import app.reseam.patch.types.MethodRef
import app.reseam.patch.after
import app.reseam.patch.patch

private val elementHooks = RunList<ExtMethod>()

private val morpheOrder = listOf(
    VideoActionBarLayoutPatch.setVideoActionBarLayout,
    ActionButtonsFilter.hideActionButtons,
    VideoActionBarLayoutPatch.setVideoMetadata,
    RestoreOriginalTitlesPatch.restoreOriginalElementTitle,
    HomeFeedChannelNamesPatch.onElementLoaded,
    FeedCardLayoutPatch.setFeedCardLayout,
    FeedVideoCards.onElementLoaded,
    PostImageDownloadPatch.onElementLoaded,
    AdsFilter.hidePremiumPromotionCard,
    CommentsFilter.onCommentsLoaded,
    ChannelHeaderLayoutPatch.onElementLoaded,
    FeedComponentsFilter.hidePageHeaderButtons,
    FeedComponentsFilter.hideMembersOnlyChip,
    // The grid rows are recorded before the filters below change them.
    ChannelGridReflow.recordElement,
    LegacyGridReflow.onElement,
    LegacyElementFilter.filterElement,
    WatchedVideoFilter.filterElement,
    UnwatchedChannelButton.onElementLoaded,
    LayoutComponentsFilter.setPostButtons,
    PlayerPatch.hideNativeBottomSheetHeader,
    AdvancedVideoQualityMenuPatch.openQualityMenuOfPlayer,
    ThumbnailQueuePatch.markCard,
    ReturnYouTubeDislikeVideoDetailsPatch.addDislikesRow,
)

val elementProtoParserHookPatch = patch {
    dependsOn(
        sharedExtensionPatch,
        fixProtoLibraryPatch,
    )

    afterDependents {
        newElementProtoParserFingerprint.after {
            returnValue(elementHooks.values.inMorpheOrder(morpheOrder).fold(result) { element, hook -> call(hook, element) })
        }
    }
}

/** Passes every parsed element through [hook], which returns the element to use. */
fun hookElement(hook: ExtMethod) = elementHooks.add(hook)

/**
 * The static method of the class of the element hook that reads the element of a message and passes it through
 * the hook, such as `ajbv.b(Lasas;)[B` of YouTube 20.05. It is called with the message that holds the element.
 *
 * @return The method, or null if the class has none or more than one.
 */
internal fun elementProtoParserMessageMethod(): MethodRef? {
    val hooked = newElementProtoParserFingerprint.method

    return hooked.classDef.methods.singleOrNull { method ->
        AccessFlags.STATIC.isSet(method.info.accessFlags) &&
                method.returnType == "[B" &&
                method.parameterTypes.size == 1 &&
                method.parameterTypes[0] != hooked.parameterTypes[0] &&
                !method.name.startsWith("patch_")
    }?.let { MethodRef(it.owner, it.name, it.proto) }
}
