/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches/pull/3580
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to this code.
 * Modified by lavinhoque33, 2026-12-03
 */

package app.morphe.patches.youtube.interaction.continuewatching

import app.morphe.extension.youtube.patches.bindings.DisableContinueWatchingPromptPatch
import app.morphe.patches.shared.exactFlags
import app.morphe.patches.youtube.utils.playservice.is_21_30_or_greater
import app.morphe.patches.youtube.utils.playservice.versionCheckPatch
import app.morphe.patches.youtube.utils.settings.SettingsRows
import app.morphe.patches.youtube.utils.settings.settingsPatch
import app.morphe.patches.youtube.utils.settings.youtubeSettings
import app.reseam.patch.Type
import app.reseam.patch.before
import app.reseam.patch.dex.AccessFlags
import app.reseam.patch.dex.Opcode
import app.reseam.patch.dex.literal
import app.reseam.patch.dex.methodRef
import app.reseam.patch.method
import app.reseam.patch.patch
import app.reseam.patch.point
import app.reseam.patch.dex.opcode
import app.reseam.patch.types.Instruction
import app.reseam.patch.types.MethodRef

private const val TIME_UNIT = "Ljava/util/concurrent/TimeUnit;"
private const val OPTIONAL = "Lj\$/util/Optional;"
private const val CONFIRM_FLAG = 45381478L

private val inactivityTimer = method("Autoplay inactivity timer") {
    exactFlags(AccessFlags.PUBLIC or AccessFlags.FINAL)
    params()
    returns("V")
    accesses { owner(TIME_UNIT); name("MINUTES") }
    calls { owner(TIME_UNIT); name("toMillis"); params("J"); returns("J") }
    calls { owner("Landroid/animation/ObjectAnimator;"); name("ofObject") }
}

private val inactivityBranch = inactivityTimer.point {
    field { owner(TIME_UNIT); name("MINUTES") }
    where { opcode == Opcode.SGET_OBJECT }
    then(within = 5) { invokeVirtual { owner(TIME_UNIT); name("toMillis"); params("J"); returns("J") } }
    then(within = 2) { opcode(Opcode.CMP_LONG) }
    then { opcode(Opcode.IF_LTZ, Opcode.IF_GEZ) }
}

private fun Instruction.virtualCall(): MethodRef? =
    if (opcode == Opcode.INVOKE_VIRTUAL) methodRef else null

private fun confirmDialogPredicate(modern: Boolean) = method("Autoplay confirmation (modern=$modern)") {
    exactFlags(AccessFlags.PROTECTED or AccessFlags.FINAL)
    params()
    returns("Z")
    if (modern) literals(CONFIRM_FLAG)
    calls { owner(OPTIONAL); name("isPresent"); params(); returns("Z") }
    custom {
        val body = instructions
        fun following(start: Int, distance: Int, matches: (Instruction) -> Boolean): Int? =
            (start + 1..minOf(start + distance, body.lastIndex)).firstOrNull { matches(body[it]) }

        body.indices.any { i ->
            val booleanCall = if (modern) {
                if (body[i].literal != CONFIRM_FLAG) return@any false
                following(i, 2) { it.virtualCall()?.proto?.endsWith(")Z") == true } ?: return@any false
            } else {
                if (body[i].virtualCall()?.proto != "()Z") return@any false
                i
            }
            val countdown = following(booleanCall, 6) { it.virtualCall()?.proto == "()I" } ?: return@any false
            following(countdown, 6) {
                it.virtualCall() == MethodRef(OPTIONAL, "isPresent", "()Z")
            } != null
        }
    }
}

private val modernConfirmDialog = confirmDialogPredicate(modern = true)
private val legacyConfirmDialog = confirmDialogPredicate(modern = false)
private val rows = SettingsRows()

/** Runtime option in Player components, independent of the startup miniplayer prompt. */
internal val disableContinueWatchingPromptPatch = patch {
    dependsOn(settingsPatch, versionCheckPatch)
    settings(youtubeSettings) { rows.sections() }

    execute {
        val confirm = if (is_21_30_or_greater) modernConfirmDialog else legacyConfirmDialog
        // Resolve both before editing so an unsupported target can't expose a half-installed option.
        confirm.method
        inactivityBranch.instruction
        inactivityBranch.captureAs("comparison", Type.Int).before {
            val comparison = capture("comparison")
            comparison.assign(DisableContinueWatchingPromptPatch.adjustInactivityComparison(comparison))
        }
        confirm.before {
            whenTrue(DisableContinueWatchingPromptPatch.disableConfirmDialog()) { returnValue(bool(false)) }
        }
        rows.addPreference(arrayOf("SETTINGS: DISABLE_CONTINUE_WATCHING_PROMPT"))
    }
}
