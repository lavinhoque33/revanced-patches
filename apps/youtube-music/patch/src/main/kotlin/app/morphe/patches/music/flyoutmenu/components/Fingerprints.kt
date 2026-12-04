// Modified by lavinhoque33, 2026-12-03.

package app.morphe.patches.music.flyoutmenu.components

import app.morphe.patches.music.utils.resourceid.endButtonsContainer
import app.morphe.patches.music.utils.resourceid.touchOutside
import app.morphe.patches.music.utils.resourceid.trimSilenceSwitch
import app.morphe.patches.shared.exactFlags
import app.morphe.patches.shared.paramsLike
import app.reseam.patch.classTarget
import app.reseam.patch.dex.AccessFlags
import app.reseam.patch.dex.Opcode
import app.reseam.patch.dex.fieldRef
import app.reseam.patch.dex.methodRef
import app.reseam.patch.dex.opcode
import app.reseam.patch.dex.returnType
import app.reseam.patch.method
import app.reseam.patch.methods
import app.reseam.patch.point

internal val endButtonsContainerFingerprint = method("endButtonsContainerFingerprint") {
    returns("V")
    literals(endButtonsContainer)
}

internal val menuItemFingerprint = method("menuItemFingerprint") {
    returns("V")
    exactFlags(AccessFlags.PUBLIC or AccessFlags.FINAL)
    params()
    opcodeSequence(
        Opcode.CHECK_CAST,
        Opcode.INVOKE_DIRECT,
        Opcode.MOVE_RESULT_OBJECT
    )
    strings("toggleMenuItemMutations")
}

/** The text view of the menu item, then its image view. */
internal val menuItemViews = menuItemFingerprint.point {
    opcode(Opcode.CHECK_CAST)
    then { opcode(Opcode.INVOKE_DIRECT) }
    then { opcode(Opcode.MOVE_RESULT_OBJECT) }
}.previous { opcode(Opcode.CHECK_CAST) }

// From 9.44 the row builder and the text/icon binder are separate methods of the same presenter.
private val splitMenuItem = method("splitMenuItem") {
    returns("V")
    exactFlags(AccessFlags.PUBLIC or AccessFlags.FINAL)
    params()
    strings("toggleMenuItemMutations")
    custom {
        instructions.any { it.opcode == Opcode.IGET_OBJECT && it.fieldRef?.fieldType == "Landroid/widget/FrameLayout;" }
    }
}

internal val splitMenuItemContainer = splitMenuItem.point {
    opcode(Opcode.IGET_OBJECT)
    field { type("Landroid/widget/FrameLayout;") }
}

internal val splitMenuItemBinder = method("splitMenuItemBinder") {
    inClass(classTarget("split menu item presenter") { splitMenuItem.method.classDef })
    returns("V")
    exactFlags(AccessFlags.PUBLIC or AccessFlags.FINAL)
    params()
    calls { owner("Landroid/widget/TextView;"); name("setText") }
    calls { owner("Landroid/widget/ImageView;"); name("setImageResource"); params("I"); returns("V") }
    opcodeSequence(
        Opcode.IGET_OBJECT, Opcode.INVOKE_STATIC, Opcode.MOVE_RESULT_OBJECT,
        Opcode.IGET, Opcode.INVOKE_STATIC, Opcode.MOVE_RESULT_OBJECT,
    )
}

internal val splitMenuItemIconEnum = splitMenuItemBinder.point {
    opcode(Opcode.IGET_OBJECT)
    field { owner(splitMenuItemBinder.owner) }
    then { opcode(Opcode.INVOKE_STATIC) }
    then { resultOf() }
    then { opcode(Opcode.IGET); field { type("I") } }
    then {
        invokeStatic { params("I") }
        where { methodRef?.returnType?.startsWith("L") == true }
    }
    then { resultOf() }
}

internal val screenWidthFingerprint = method("screenWidthFingerprint") {
    inClass(classTarget("screenWidthParentFingerprint class") { screenWidthParentFingerprint.method.classDef })
    returns("Z")
    paramsLike("L")
    opcodeSequence(Opcode.IF_LT)
    literals(600L)
}

internal val screenWidthParentFingerprint = method("screenWidthParentFingerprint") {
    returns("Landroid/graphics/Bitmap;")
    exactFlags(AccessFlags.PUBLIC or AccessFlags.STATIC)
    custom {
        instructions.any { it.opcode == Opcode.INVOKE_VIRTUAL && it.methodRef?.name == "destroyDrawingCache" }
    }
}

internal val sleepTimerFingerprint = methods("sleepTimerFingerprint") {
    returns("Z")
    params()
    literals(45372767L)
}

internal val touchOutsideFingerprint = method("touchOutsideFingerprint") {
    returns("Landroid/view/View;")
    literals(touchOutside)
}

internal const val TRIM_SILENCE_FEATURE_FLAG = 45619123L

internal val trimSilenceConfigFingerprint = methods("trimSilenceConfigFingerprint") {
    returns("Z")
    literals(TRIM_SILENCE_FEATURE_FLAG)
}

internal val trimSilenceSwitchFingerprint = method("trimSilenceSwitchFingerprint") {
    returns("Landroid/view/View;")
    exactFlags(AccessFlags.PUBLIC or AccessFlags.FINAL)
    literals(trimSilenceSwitch)
}
