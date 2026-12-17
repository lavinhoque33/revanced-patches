/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0 or later.
 * Written by lavinhoque33, 2026-12-04.
 * Modified by lavinhoque33, 2026-12-04.
 * Modified by lavin33, 2026-12-04.
 */
package app.morphe.patches.youtube.player.buttons

import app.morphe.extension.youtube.patches.player.bindings.CenterPlaybackButtonPatch
import app.morphe.patches.shared.copyResources
import app.morphe.patches.shared.exactFlags
import app.morphe.patches.shared.mapping.ResourceType
import app.morphe.patches.shared.mapping.getResourceId
import app.morphe.patches.youtube.utils.playservice.is_21_13_or_greater
import app.reseam.patch.PatchRuntime
import app.reseam.patch.dex.AccessFlags
import app.reseam.patch.dex.Method
import app.reseam.patch.dex.Opcode
import app.reseam.patch.dex.buildInstructions
import app.reseam.patch.dex.fieldRef
import app.reseam.patch.dex.invokeRegisters
import app.reseam.patch.dex.methodRef
import app.reseam.patch.dex.opcode
import app.reseam.patch.dex.regA
import app.reseam.patch.dex.regB
import app.reseam.patch.klass
import app.reseam.patch.methods
import app.reseam.patch.point

private const val IMAGE_VIEW = "Landroid/widget/ImageView;"
private const val DRAWABLE = "Landroid/graphics/drawable/Drawable;"
private const val RESOURCES = "Landroid/content/res/Resources;"
private const val THEME = "Landroid/content/res/Resources\$Theme;"
private const val CONTEXT = "Landroid/content/Context;"

private val centerPlaybackRenderer = methods("center playback button renderer") {
    returns("V")
    exactFlags(AccessFlags.PUBLIC or AccessFlags.FINAL)
    literals(
        getResourceId(ResourceType.STRING, "accessibility_play"),
        getResourceId(ResourceType.STRING, "accessibility_pause"),
        getResourceId(ResourceType.STRING, "accessibility_replay"),
        getResourceId(ResourceType.DRAWABLE, "player_replay"),
    )
    calls { owner(CONTEXT); name("getDrawable"); params("I"); returns(DRAWABLE) }
}

/** The shadow source of the center playback glyphs, in [renderer], or in any class when it is null. */
private fun centerPlaybackShadow(renderer: String?) = methods("center playback shadow source in ${renderer ?: "app"}") {
    renderer?.let { inClass(klass(it)) }
    returns(DRAWABLE)
    params("I")
    literals(
        getResourceId(ResourceType.INTEGER, "modern_icon_shadow_size"),
        getResourceId(ResourceType.INTEGER, "modern_icon_shadow_offset_x"),
        getResourceId(ResourceType.INTEGER, "modern_icon_shadow_offset_y"),
        getResourceId(ResourceType.INTEGER, "modern_icon_shadow_alpha"),
    )
    calls { owner(RESOURCES); name("getDrawable"); params("I", THEME); returns(DRAWABLE) }
}

internal fun PatchRuntime.installCenterPlaybackDrawables() {
    resources.copyResources(
        "youtube/centerplayback", "drawable", "morphe_center_replay.xml", "morphe_center_replay_selector.xml",
    )

    val renderer = centerPlaybackRenderer.all.singleOrNull()
    if (renderer == null) {
        log.warn("Play/Pause/Replay button size: native glyph renderer not found; keeping stock glyphs.")
        return
    }

    val replay = renderer.point {
        invokeVirtual { owner(CONTEXT); name("getDrawable"); params("I"); returns(DRAWABLE) }
    }
    if (!replaceReplayLoad(renderer.method, replay.index)) {
        log.warn("Play/Pause/Replay button size: native replay loader not found; keeping stock replay glyph.")
    }

    if (is_21_13_or_greater) {
        // 21.49+ loads the shadow source in a helper class of the renderer.
        val shadow = centerPlaybackShadow(renderer.owner).all.singleOrNull()
            ?: centerPlaybackShadow(null).all.singleOrNull()
        if (shadow == null || !replaceShadowLoad(shadow.method)) {
            log.warn("Play/Pause/Replay button size: native shadow source not found; keeping stock rendering.")
        }
    }
}

private fun replaceReplayLoad(method: Method, index: Int): Boolean {
    val instructions = method.instructions
    val registers = instructions[index].invokeRegisters ?: return false
    val viewRegister = (index - 1 downTo maxOf(0, index - 6)).firstNotNullOfOrNull { position ->
        val instruction = instructions[position]
        instruction.regA.takeIf {
            instruction.opcode == Opcode.IGET_OBJECT && instruction.fieldRef?.fieldType == IMAGE_VIEW
        }
    } ?: return false
    if (viewRegister !in 0..15 || viewRegister in registers || registers.any { it !in 0..15 }) return false

    method.ensureOutsSize(3)
    method.replaceInstruction(index, buildInstructions {
        invoke(Opcode.INVOKE_STATIC, CenterPlaybackButtonPatch.loadReplay.ref, registers + viewRegister)
    }.single())
    return true
}

private fun replaceShadowLoad(method: Method): Boolean {
    val instructions = method.instructions
    val index = method.indexOfFirstInstruction {
        methodRef?.let { it.definingClass == RESOURCES && it.name == "getDrawable" } == true
    } ?: return false
    val registers = instructions[index].invokeRegisters ?: return false
    val result = instructions.getOrNull(index + 1) ?: return false
    val viewRegister = result.regA ?: return false
    val viewLoad = instructions.first()
    val field = viewLoad.fieldRef ?: return false
    val receiver = viewLoad.regB ?: return false
    if (viewLoad.opcode != Opcode.IGET_OBJECT || field.fieldType != IMAGE_VIEW || result.opcode != Opcode.MOVE_RESULT_OBJECT
        || viewRegister !in 0..15 || viewRegister in registers || registers.any { it !in 0..15 }
    ) return false

    // The original move-result overwrites this register immediately after the call.
    method.ensureOutsSize(4)
    method.replaceInstruction(index, buildInstructions {
        invoke(Opcode.INVOKE_STATIC, CenterPlaybackButtonPatch.loadShadowSource.ref, registers + viewRegister)
    }.single())
    method.insertInstructions(index, buildInstructions { iget(viewRegister, receiver, field) })
    return true
}
