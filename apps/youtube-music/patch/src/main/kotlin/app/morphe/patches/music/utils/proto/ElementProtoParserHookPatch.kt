/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to this code.
 * Modified by lavinhoque33, 2026-12-05.
 */
package app.morphe.patches.music.utils.proto

import app.morphe.extension.music.patches.ads.bindings.PremiumMenuPromotionPatch
import app.morphe.extension.music.patches.lyrics.bindings.LyricsButtonPatch
import app.morphe.patches.music.utils.extension.sharedExtensionPatch
import app.morphe.patches.shared.inMorpheOrder
import app.morphe.patches.shared.misc.fix.proto.fixProtoLibraryPatch
import app.reseam.patch.ExtMethod
import app.reseam.patch.RunList
import app.reseam.patch.after
import app.reseam.patch.patch

private val elementHooks = RunList<ExtMethod>()

/** The transforms in the order Morphe applied them: each one receives the bytes of the one before it. */
private val morpheOrder = listOf(
    PremiumMenuPromotionPatch.hideMenuItemPremiumPromo,
    LyricsButtonPatch.enableLyricsButton,
)

val elementProtoParserHookPatch = patch {
    dependsOn(sharedExtensionPatch, fixProtoLibraryPatch)

    afterDependents {
        val hooks = elementHooks.values.inMorpheOrder(morpheOrder)
        if (hooks.isNotEmpty()) {
            newElementProtoParserFingerprint.single().after {
                returnValue(hooks.fold(result) { bytes, hook -> call(hook, bytes) })
            }
        }
    }
}

/** Check before registering a transform or exposing its setting on an older app. */
internal fun hasElementProtoParser(): Boolean = protoStuffReflectionFingerprint.all.size == 1 &&
    newElementProtoParserFingerprint.all.size == 1

/** Each transform receives the bytes returned by the previous transform. */
internal fun hookElement(hook: ExtMethod) = elementHooks.add(hook)
