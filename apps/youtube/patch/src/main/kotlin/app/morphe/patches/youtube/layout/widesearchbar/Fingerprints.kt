/*
 * Copyright (C) 2026 anddea
 * https://github.com/anddea/revanced-patches
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to this code.
 * Modified by lavinhoque33, 2026-12-04.
 * Modified by lavin33, 2026-12-04.
 */

package app.morphe.patches.youtube.layout.widesearchbar

import app.morphe.patches.shared.exactFlags
import app.morphe.patches.shared.paramsLike
import app.morphe.patches.youtube.utils.navigation.ToolbarLayoutFingerprint
import app.morphe.patches.youtube.utils.resourceid.youTubeLogo
import app.reseam.patch.classTarget
import app.reseam.patch.dex.AccessFlags
import app.reseam.patch.dex.Opcode
import app.reseam.patch.dex.fieldRef
import app.reseam.patch.dex.methodRef
import app.reseam.patch.dex.opcode
import app.reseam.patch.klass
import app.reseam.patch.method

private const val IMAGE_VIEW = "Landroid/widget/ImageView;"
private const val ELEVATED_APP_BAR = "Lcom/google/android/apps/youtube/app/ui/actionbar/ElevatedAppBarLayout;"

internal const val LEGACY_PANE_DESCRIPTOR =
    "Lcom/google/android/apps/youtube/app/common/ui/navigation/PaneDescriptor;"
internal const val YOU_BROWSE_ID = "FElibrary"

private val YouTubeDoodlesImageViewFingerprint = method("YouTubeDoodlesImageViewFingerprint") {
    exactFlags(AccessFlags.PUBLIC or AccessFlags.FINAL)
    returns("Landroid/view/View;")
    paramsLike("L", "L")
    literals(youTubeLogo)
}

internal val ActionbarRingoViewFingerprint = method("ActionbarRingoViewFingerprint") {
    inClass(classTarget("YouTubeDoodlesImageViewFingerprint class") {
        YouTubeDoodlesImageViewFingerprint.method.classDef
    })
    exactFlags(AccessFlags.PUBLIC or AccessFlags.FINAL)
    returns("Landroid/view/View;")
    paramsLike("L", "L")
    calls { owner(IMAGE_VIEW); name("setContentDescription"); params("Ljava/lang/CharSequence;"); returns("V") }
    calls {
        owner(IMAGE_VIEW); name("setOnClickListener"); params($$"Landroid/view/View$OnClickListener;"); returns("V")
    }
    calls { owner(IMAGE_VIEW); name("setClickable"); params("Z"); returns("V") }
}

/** The app bar controller binds a pane model into the stock toolbar. */
internal val NativeYouToolbarBindFingerprint = method("NativeYouToolbarBindFingerprint") {
    inClass(classTarget("ToolbarLayoutFingerprint class") { ToolbarLayoutFingerprint.method.classDef })
    returns("V")
    paramsLike("L", "Z")
    calls { owner(ELEVATED_APP_BAR); name("bringToFront"); params(); returns("V") }
}

/** Reads the stock endpoint decoder without modifying the generic bar's renderer selection. */
internal val LibraryBrowseIdReaderFingerprint = method("LibraryBrowseIdReaderFingerprint") {
    inClass(classTarget("ActionbarRingoViewFingerprint class") { ActionbarRingoViewFingerprint.method.classDef })
    exactFlags(AccessFlags.PRIVATE or AccessFlags.FINAL)
    returns("V")
    paramsLike("L")
    strings(YOU_BROWSE_ID)
}

/** Below 20.31 the pane descriptor decodes its endpoint from the saved arguments. */
internal val LegacyPaneEndpointFingerprint = method("LegacyPaneEndpointFingerprint") {
    inClass(klass(LEGACY_PANE_DESCRIPTOR))
    paramCount(0)
    opcodeSequence(Opcode.IGET_OBJECT, Opcode.INVOKE_STATIC, Opcode.MOVE_RESULT_OBJECT, Opcode.RETURN_OBJECT)
    custom {
        returnType.startsWith("L") && instructions.indices.any { index ->
            instructions[index].opcode == Opcode.IGET_OBJECT &&
                instructions[index].fieldRef?.fieldType == "Landroid/os/Bundle;" &&
                instructions.getOrNull(index + 1)?.opcode == Opcode.INVOKE_STATIC &&
                instructions.getOrNull(index + 2)?.opcode == Opcode.MOVE_RESULT_OBJECT &&
                instructions.getOrNull(index + 3)?.opcode == Opcode.RETURN_OBJECT
        }
    }
}

/** Below 20.31 the You pane is recognized by this static endpoint predicate. */
internal fun legacyLibraryPredicateFingerprint(endpointType: String) = method("legacyLibraryPredicateFingerprint") {
    exactFlags(AccessFlags.PUBLIC or AccessFlags.STATIC)
    returns("Z")
    params(endpointType)
    strings(YOU_BROWSE_ID)
    custom {
        instructions.indices.any { index ->
            instructions[index].opcode == Opcode.CONST_STRING &&
                instructions.getOrNull(index + 1)?.methodRef?.let {
                    it.definingClass == $$"Lj$/util/Objects;" && it.name == "equals"
                } == true &&
                instructions.getOrNull(index + 2)?.opcode == Opcode.MOVE_RESULT &&
                instructions.getOrNull(index + 3)?.opcode == Opcode.RETURN
        }
    }
}
