/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches
 * See NOTICE for the GPLv3 Section 7 terms that apply to this code.
 * Modified by lavinhoque33, 2026-12-04.
 */

package app.morphe.patches.youtube.layout.flyout

import app.morphe.extension.youtube.patches.queue.bindings.ThumbnailQueueHost
import app.morphe.patches.youtube.interaction.feedactions.FeedComponentHostLayoutFingerprint
import app.morphe.patches.youtube.interaction.feedactions.FeedComponentHostTouchFingerprint
import app.reseam.patch.PatchRuntime
import app.reseam.patch.addMethod
import app.reseam.patch.after
import app.reseam.patch.before
import app.reseam.patch.dex.AccessFlags
import app.reseam.patch.klass
import app.reseam.patch.methods

private const val HOST = "Lcom/facebook/litho/ComponentHost;"
private const val NODE = "(Landroid/view/accessibility/AccessibilityNodeInfo;)V"
private const val INITIALIZE = "onInitializeAccessibilityNodeInfo"

internal fun PatchRuntime.hookThumbnailQueueAccessibility(): Boolean {
    val host = klass(HOST)
    val superclass = checkNotNull(host.classDef.info.superclass)
    val perform = methods("Litho host accessibility action") {
        inClass(host)
        name("performAccessibilityAction")
        params("I", "Landroid/os/Bundle;")
        returns("Z")
    }.all.singleOrNull()
    if (perform == null || host.classDef.methods.any { it.name == INITIALIZE && it.proto == NODE }) {
        log.warn("Add to queue: the thumbnail accessibility hooks are unavailable")
        return false
    }
    host.addMethod(INITIALIZE, NODE, AccessFlags.PUBLIC) {
        thisObject.callSuper(superclass, INITIALIZE, NODE, param(0))
        ThumbnailQueueHost.addAccessibilityAction(thisObject, param(0))
        returnVoid()
    }
    perform.before {
        whenTrue(ThumbnailQueueHost.performAccessibilityAction(thisObject, param(0))) { returnTrue() }
    }
    FeedComponentHostLayoutFingerprint.after { ThumbnailQueueHost.onLayout(thisObject) }
    FeedComponentHostTouchFingerprint.before {
        whenTrue(ThumbnailQueueHost.onTouch(thisObject, param(0))) { returnTrue() }
    }
    return true
}
