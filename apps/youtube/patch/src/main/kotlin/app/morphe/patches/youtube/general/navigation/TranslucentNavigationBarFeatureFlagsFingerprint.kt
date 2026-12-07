/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches
 *
 * Original hard forked code:
 * https://github.com/ReVanced/revanced-patches/commit/724e6d61b2ecd868c1a9a37d465a688e83a74799
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to Morphe contributions.
 * Modified by lavinhoque33, 2026-12-04.
 */

package app.morphe.patches.youtube.general.navigation

import app.reseam.patch.ExtMethod
import app.reseam.patch.PatchRuntime
import app.reseam.patch.dex.Opcode
import app.reseam.patch.dex.invokeRegisters
import app.reseam.patch.dex.literal
import app.reseam.patch.dex.methodRef
import app.reseam.patch.dex.opcode
import app.reseam.patch.dex.parameterTypes
import app.reseam.patch.dex.writers
import app.reseam.patch.methods
import app.morphe.patches.shared.overrideResult
import app.reseam.patch.points
import app.reseam.patch.types.Instruction

/**
 * Feature flags of the translucent navigation bar. 21.29 and older read each of them with a single
 * accessor method, newer targets read them inline in many classes, sometimes more than once in
 * the same method.
 */
internal val TRANSLUCENT_NAVIGATION_BAR_FEATURE_FLAGS = listOf(
    45630927L, // Blurred, translucent background of the navigation bar.
    NAVIGATION_BAR_COVERS_SYSTEM_BUTTONS_FLAG,
    FEED_BEHIND_NAVIGATION_BAR_FLAG,
    TRANSLUCENT_NAVIGATION_BAR_STYLE_FLAG
)

/**
 * Navigation bar also covers the system navigation buttons, which adds the room for them
 * to the navigation bar height.
 */
internal const val NAVIGATION_BAR_COVERS_SYSTEM_BUTTONS_FLAG = 45632194L

/**
 * Feed laid out behind the navigation bar instead of above it. The page then ends at the bottom
 * of the screen, and its list gets the navigation bar height as bottom padding.
 */
internal const val FEED_BEHIND_NAVIGATION_BAR_FLAG = 45631257L

/**
 * Translucent style of the navigation bar before Android 12, which tells the pages that they can be seen
 * through the bar, so they are laid out behind it. From Android 12 the blurred background tells it instead.
 */
internal const val TRANSLUCENT_NAVIGATION_BAR_STYLE_FLAG = 45633329L

/**
 * Use reaching definitions to track every read, even when a flag is shared across branches.
 *
 * @return How many boolean reads of the flag were hooked. It is zero when the app never reads the flag.
 */
internal fun PatchRuntime.overrideNavigationFeatureFlag(flag: Long, override: ExtMethod): Int {
    var hookedReads = 0
    for (target in methods("Feature flag $flag") { literals(flag) }.all) {
        val code = target.method
        val reads = target.points("Boolean reads of feature flag $flag") {
            invoke { hasParam("J"); returns("Z") }
            then { opcode(Opcode.MOVE_RESULT) }
        }.all.filter { result ->
            readsFlag(code.instructions, result.index - 1, flag) { index, register ->
                code.writers(index, register)?.indices
            }
        }
        if (reads.isEmpty()) log.warn("Feature flag $flag: no boolean read matched in " + code.name)
        reads.forEach { point -> point.overrideResult { call(override, it) } }
        hookedReads += reads.size
    }
    return hookedReads
}

/**
 * Whether the call at [callIndex] reads [flag]: every instruction that can write one of its 64-bit arguments
 * sets the flag literal.
 *
 * @param writers The indices of the instructions that can write the register at the given index, or null when
 * they are unknown.
 */
internal fun readsFlag(
    code: List<Instruction>,
    callIndex: Int,
    flag: Long,
    writers: (index: Int, register: Int) -> List<Int>?,
): Boolean {
    val invoke = code[callIndex]
    val arguments = invoke.invokeRegisters ?: return false
    var slot = if (invoke.opcode == Opcode.INVOKE_STATIC || invoke.opcode == Opcode.INVOKE_STATIC_RANGE) 0 else 1
    return invoke.methodRef!!.parameterTypes.any { parameter ->
        val register = arguments.getOrNull(slot)
        slot += if (parameter == "J" || parameter == "D") 2 else 1
        if (parameter != "J" || register == null) return@any false
        val writing = writers(callIndex, register) ?: return@any false
        writing.isNotEmpty() && writing.all { code[it].literal == flag }
    }
}
