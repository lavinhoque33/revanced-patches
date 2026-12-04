/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0.
 * Written by lavinhoque33, 2026-12-04.
 */

package app.morphe.patches.music.layout.overlayfilter

import app.morphe.patches.shared.mapping.ResourceType
import app.morphe.patches.shared.mapping.getResourceId
import app.reseam.patch.dex.Method as ReseamMethod
import app.reseam.patch.dex.Opcode
import app.reseam.patch.dex.methodRef
import app.reseam.patch.dex.opcode
import app.reseam.patch.dex.stringValue
import app.reseam.patch.dex.typeRef
import app.reseam.patch.method

internal const val DIALOG = "Landroid/app/Dialog;"
private const val BOTTOM_SHEET_BEHAVIOR = "Lcom/google/android/material/bottomsheet/BottomSheetBehavior;"

/** The Material bottom sheet dialog, found by its layout and the behavior it holds. */
internal val BottomSheetDialogFingerprint = method("BottomSheetDialogFingerprint") {
    returns("V")
    params()
    literals(getResourceId(ResourceType.LAYOUT, "design_bottom_sheet_dialog"))
    custom { classDef.fields.any { it.fieldType == BOTTOM_SHEET_BEHAVIOR } }
}

/**
 * The contextual menu scrim resolves its theme color into its own Paint, rather than a View background. Only its
 * drawing is hooked, because the same color is used by unrelated views.
 */
internal val ContextualMenuScrimConstructorFingerprint = method("ContextualMenuScrimConstructorFingerprint") {
    name("<init>")
    returns("V")
    literals(getResourceId(ResourceType.ATTR, "ytOverlayBackgroundMedium"))
    callsMethod { name == "setColor" && definingClass == "Landroid/graphics/Paint;" }
}

/** The tagged FragmentManager lookup of a player dialog, followed to the concrete fragment, not the shared one. */
internal fun playerDialogLookupFingerprint(tag: String) = method("playerDialogLookupFingerprint $tag") {
    strings(tag)
    custom {
        val lookup = instructions.indexOfFirst { it.opcode == Opcode.CONST_STRING && it.stringValue == tag }
        lookup >= 0 && fragmentTypeAfterLookup(lookup) != null
    }
}

/** The fragment type a tagged lookup casts to, or null when the instructions after the tag have another shape. */
internal fun ReseamMethod.fragmentTypeAfterLookup(tagIndex: Int): String? {
    val after = instructions.drop(tagIndex + 1).take(4)
    if (after.size < 4) return null

    val (find, result, check, cast) = after
    val isFind = find.methodRef?.proto?.startsWith("(Ljava/lang/String;)") == true
    val isShape = result.opcode == Opcode.MOVE_RESULT_OBJECT && check.opcode == Opcode.IF_EQZ &&
        cast.opcode == Opcode.CHECK_CAST
    return if (isFind && isShape) cast.typeRef else null
}
