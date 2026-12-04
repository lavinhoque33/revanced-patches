/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0.
 * Written by lavinhoque33, 2026-12-04.
 */

package app.morphe.patches.music.layout.overlayfilter

import app.morphe.extension.music.patches.general.bindings.OverlayFilterPatch
import app.morphe.patches.music.utils.compatibility.Constants.COMPATIBILITY_YOUTUBE_MUSIC
import app.morphe.patches.music.utils.patch.PatchList.HIDE_OVERLAY_FILTER
import app.morphe.patches.music.utils.resourceid.sharedResourceIdPatch
import app.morphe.patches.music.utils.settings.CategoryType
import app.morphe.patches.music.utils.settings.SettingsRows
import app.morphe.patches.music.utils.settings.musicSettings
import app.morphe.patches.music.utils.settings.settingsPatch
import app.morphe.patches.shared.mapping.resourceMappingPatch
import app.reseam.patch.PatchRuntime
import app.reseam.patch.dex.AccessFlags
import app.reseam.patch.dex.DexClass
import app.reseam.patch.dex.Method as ReseamMethod
import app.reseam.patch.dex.Opcode
import app.reseam.patch.dex.buildInstructions
import app.reseam.patch.dex.descriptor
import app.reseam.patch.dex.fieldRef
import app.reseam.patch.dex.invokeRegisters
import app.reseam.patch.dex.methodRef
import app.reseam.patch.dex.opcode
import app.reseam.patch.dex.stringValue
import app.reseam.patch.patch
import app.reseam.patch.types.FieldRef
import app.reseam.patch.types.NewMethod

private val rows = SettingsRows()

private const val ON_START = "onStart"
private const val ON_START_PROTO = "()V"
private const val DIALOG_SHOW = "$DIALOG->show()V"

/** Player menus, by the name the user knows them and the tag the app finds their fragment by. */
private val playerDialogTags = mapOf(
    "Playback speed" to "PLAYBACK_RATE_MENU_BOTTOM_SHEET_FRAGMENT",
    "Quality" to "VIDEO_QUALITIES_MENU_BOTTOM_SHEET_FRAGMENT",
    "Sleep timer" to "SLEEP_TIMER_MENU_BOTTOM_SHEET_FRAGMENT",
    "Sleep timer status" to "SLEEP_TIMER_STATUS_BOTTOM_SHEET_FRAGMENT",
)

@Suppress("unused")
val overlayFilterPatch = patch(HIDE_OVERLAY_FILTER.title) {
    description(HIDE_OVERLAY_FILTER.summary)
    compatibleWith(COMPATIBILITY_YOUTUBE_MUSIC)

    dependsOn(
        settingsPatch,
        sharedResourceIdPatch,
        resourceMappingPatch,
    )

    settings(musicSettings) { rows.sections() }

    execute {
        val bottomSheet = hookBottomSheetDialog()
        if (!bottomSheet) log.warn("Hide overlay filter: bottom sheet window hook unavailable.")

        val scrim = hookContextualMenuScrim()
        if (!scrim) log.warn("Hide overlay filter: contextual menu scrim hook unavailable.")

        val playerDialogs = playerDialogTags.count { (role, tag) ->
            hookPlayerDialog(tag).also { hooked ->
                if (!hooked) log.warn("Hide overlay filter: $role dialog window hook unavailable.")
            }
        }

        if (!bottomSheet && !scrim && playerDialogs == 0) return@execute

        rows.addSwitchPreference(CategoryType.PLAYER, "revanced_hide_overlay_filter")
        HIDE_OVERLAY_FILTER.markIncluded()
    }
}

/** The register of `this`: the last register of a method without other parameters. */
private fun ReseamMethod.thisRegister() = registersSize - 1

/** Calls the extension with the dialog in [register] at [index]. */
private fun ReseamMethod.insertDimUpdate(index: Int, register: Int) {
    ensureOutsSize(1)
    insertInstructions(index, buildInstructions {
        invokeRange(Opcode.INVOKE_STATIC_RANGE, OverlayFilterPatch.updateDialogDim.ref, register, 1)
    })
}

/** The layout is cached but onStart is called again when the same dialog is shown, so the hook runs there. */
private fun PatchRuntime.hookBottomSheetDialog(): Boolean {
    val dialog = runCatching { BottomSheetDialogFingerprint.method.classDef }.getOrNull() ?: return false
    val onStart = dialog.methods.firstOrNull { it.name == ON_START && it.proto == ON_START_PROTO } ?: return false
    val superCall = onStart.instructions.indexOfFirst {
        it.opcode == Opcode.INVOKE_SUPER && it.methodRef?.name == ON_START
    }
    if (superCall < 0) return false

    onStart.insertDimUpdate(superCall + 1, onStart.thisRegister())
    return true
}

/** Hooks the drawing of the contextual menu scrim, so the scrim is not drawn while the setting is on. */
private fun PatchRuntime.hookContextualMenuScrim(): Boolean {
    val scrim = runCatching { ContextualMenuScrimConstructorFingerprint.method.classDef }.getOrNull() ?: return false
    val draw = scrim.methods.firstOrNull {
        it.name == "onDraw" && it.proto == "(Landroid/graphics/Canvas;)V"
    } ?: return false

    val call = draw.instructions.singleOrNull {
        it.opcode == Opcode.INVOKE_VIRTUAL && it.methodRef?.name == "drawPaint" &&
            it.methodRef?.definingClass == "Landroid/graphics/Canvas;"
    } ?: return false
    val registers = call.invokeRegisters ?: return false
    if (registers.size != 2) return false

    draw.replaceInstruction(
        draw.instructions.indexOf(call),
        buildInstructions { invoke(Opcode.INVOKE_STATIC, OverlayFilterPatch.drawMenuScrim.ref, registers) }.single(),
    )
    return true
}

/**
 * The stock DialogFragment shows a regular Dialog. The hook runs after onStart has applied the window attributes of
 * the dialog, without changing the panel layout, the dim amount or the animation.
 */
private fun PatchRuntime.hookPlayerDialog(tag: String): Boolean {
    val lookup = runCatching { playerDialogLookupFingerprint(tag).method }.getOrNull() ?: return false
    val tagIndex = lookup.instructions.indexOfFirst { it.stringValue == tag }
    val fragmentType = lookup.fragmentTypeAfterLookup(tagIndex) ?: return false
    val fragment = bytecode.findClass(fragmentType) ?: return false
    val parent = fragment.superclass ?: return false

    val ancestors = generateSequence(bytecode.findClass(parent)) { it.superclass?.let(bytecode::findClass) }.toList()
    val dialog = ancestors.firstNotNullOfOrNull { it.dialogOfShowingOnStart() } ?: return false

    val onStart = fragment.methods.firstOrNull { it.name == ON_START && it.proto == ON_START_PROTO }
    if (onStart != null) return hookOwnOnStart(onStart, dialog)

    return overrideOnStart(fragment, parent, ancestors, dialog)
}

/** The Dialog field the onStart of a fragment shows, when this class has one. */
private fun DexClass.dialogOfShowingOnStart(): FieldRef? {
    val onStart = methods.firstOrNull { it.name == ON_START && it.proto == ON_START_PROTO } ?: return null
    if (onStart.instructions.none { it.methodRef?.descriptor == DIALOG_SHOW }) return null

    return onStart.instructions
        .mapNotNull { it.fieldRef?.takeIf { field -> it.opcode == Opcode.IGET_OBJECT && field.fieldType == DIALOG } }
        .distinct()
        .singleOrNull()
}

private fun hookOwnOnStart(onStart: ReseamMethod, dialog: FieldRef): Boolean {
    val first = onStart.instructions.firstOrNull() ?: return false
    if (first.opcode != Opcode.INVOKE_SUPER || first.methodRef?.name != ON_START || onStart.registersSize !in 2..16) {
        return false
    }

    // v0 is free after the super call, which is the first instruction.
    onStart.ensureOutsSize(1)
    onStart.insertInstructions(1, buildInstructions {
        iget(0, onStart.thisRegister(), dialog)
        invokeRange(Opcode.INVOKE_STATIC_RANGE, OverlayFilterPatch.updateDialogDim.ref, 0, 1)
    })
    return true
}

/** Some older player fragments inherit a final onStart. Overriding it would prevent the class from loading. */
private fun overrideOnStart(fragment: DexClass, parent: String, ancestors: List<DexClass>, dialog: FieldRef): Boolean {
    val inherited = ancestors.firstNotNullOfOrNull { ancestor ->
        ancestor.virtualMethods.firstOrNull { it.name == ON_START && it.proto == ON_START_PROTO }
    } ?: return false
    if ((inherited.info.accessFlags.toInt() and AccessFlags.FINAL) != 0) return false

    fragment.addMethod(
        NewMethod(
            ON_START,
            ON_START_PROTO,
            AccessFlags.PUBLIC.toUInt(),
            2u,
            1u,
            1u,
            buildInstructions {
                invokeSuper(parent, ON_START, ON_START_PROTO, 1)
                iget(0, 1, dialog)
                invokeRange(Opcode.INVOKE_STATIC_RANGE, OverlayFilterPatch.updateDialogDim.ref, 0, 1)
                returnVoid()
            },
            emptyList(),
            emptyList(),
        )
    )
    return true
}
