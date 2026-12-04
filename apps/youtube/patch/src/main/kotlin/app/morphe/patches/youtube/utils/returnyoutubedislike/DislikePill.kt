/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to Morphe contributions.
 * Modified by lavinhoque33, 2026-12-04.
 */

package app.morphe.patches.youtube.utils.returnyoutubedislike

import app.morphe.extension.youtube.returnyoutubedislike.bindings.DislikePill
import app.reseam.patch.PatchRuntime
import app.reseam.patch.after
import app.reseam.patch.before
import app.reseam.patch.dex.AccessFlags
import app.reseam.patch.klass
import app.reseam.patch.methods
import app.reseam.patch.point
import app.reseam.patch.replace

private const val HOST = "Lcom/facebook/litho/ComponentHost;"
private const val YOGA_NATIVE = "Lcom/facebook/yoga/YogaNative;"
private const val YOGA_NODE = "Lcom/facebook/yoga/YogaNodeJNIBase;"
private const val SET_WIDTH = "jni_YGNodeStyleSetWidthJNI"
private const val SET_MARGIN = "jni_YGNodeStyleSetMarginJNI"

internal fun PatchRuntime.hookDislikePill() {
    val host = methods("dislike pill host description") {
        inClass(klass(HOST))
        name("setContentDescription")
        params("Ljava/lang/CharSequence;")
        returns("V")
    }.all.singleOrNull()
    val width = methods("dislike pill width setter") {
        inClass(klass(YOGA_NODE))
        params("F")
        returns("V")
        calls { owner(YOGA_NATIVE); name(SET_WIDTH); params("J", "F"); returns("V") }
    }.all.singleOrNull()
    val margin = methods("dislike pill margin setter") {
        inClass(klass(YOGA_NATIVE))
        name(SET_MARGIN)
        flags(AccessFlags.PUBLIC or AccessFlags.STATIC)
        params("J", "I", "F")
        returns("V")
    }.all.singleOrNull()
    if (host == null || width == null || margin == null) {
        log.warn("Return YouTube Dislike: Morphe-style pill is unavailable; retaining the stock layout")
        return
    }

    // This call stays in Yoga's package, where the native width setter is accessible.
    width.point { invokeStatic { owner(YOGA_NATIVE); name(SET_WIDTH) } }
        .captureArgumentAs("node", 0, "J")
        .captureArgumentAs("width", 1, "F")
        .after {
            whenTrue(DislikePill.isEnabled()) {
                val marginValue = DislikePill.getMargin(capture("width"))
                val edge = DislikePill.getMarginEdge(marginValue)
                whenEqual(edge, int(-1)) { }.otherwise {
                    callStatic(YOGA_NATIVE, SET_MARGIN, "(JIF)V", capture("node"), edge, marginValue)
                }
            }
        }
    host.before { DislikePill.onContentDescription(thisObject, param(0)) }
    DislikePill.isAvailable.target.replace { returnTrue() }
}
