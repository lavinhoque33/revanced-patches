package app.morphe.patches.youtube.utils.castbutton

import app.morphe.patches.shared.mapping.ResourceType
import app.morphe.patches.shared.mapping.getResourceId
import app.reseam.patch.classTarget
import app.reseam.patch.dex.AccessFlags
import app.reseam.patch.dex.Opcode
import app.reseam.patch.dex.typeRef
import app.reseam.patch.method
import app.reseam.patch.point

internal val MenuItemInitializeFingerprint = method("MenuItemInitializeFingerprint") {
    flags(AccessFlags.PUBLIC or AccessFlags.FINAL)
    returns("V")
    literals(getResourceId(ResourceType.LAYOUT, "castmediaroutebutton"))
    calls { name("setShowAsAction") }
    custom { info.accessFlags.toInt() == (AccessFlags.PUBLIC or AccessFlags.FINAL) }
}

private val menuItemInitializeClass = classTarget("MenuItemInitializeFingerprint class") {
    MenuItemInitializeFingerprint.method.classDef
}

internal val MenuItemVisibilityFingerprint = method("MenuItemVisibilityFingerprint") {
    inClass(menuItemInitializeClass)
    flags(AccessFlags.PUBLIC or AccessFlags.FINAL)
    returns("V")
    params("Z")
    calls { name("setVisible") }
    custom { info.accessFlags.toInt() == (AccessFlags.PUBLIC or AccessFlags.FINAL) }
}

internal val ModernMenuItemVisibilityFingerprint = method("ModernMenuItemVisibilityFingerprint") {
    inClass(menuItemInitializeClass)
    flags(AccessFlags.PUBLIC or AccessFlags.FINAL)
    returns("V")
    calls { name("setVisible") }
    custom { info.accessFlags.toInt() == (AccessFlags.PUBLIC or AccessFlags.FINAL) }
}

internal val toolbarCastEntryPoint = method("Native Cast entry point") {
    flags(AccessFlags.PUBLIC or AccessFlags.STATIC)
    params("Landroid/view/MenuItem;")
    calls { name("getActionView") }
    opcode(Opcode.CHECK_CAST)
    custom { instructions.any { it.typeRef == "Lcom/google/android/libraries/youtube/mdx/mediaroute/entrypoint/MdxEntryPointButton;" } }
}

internal val toolbarCastSelection = method("Toolbar Cast and Companion selection") {
    paramCount(3)
    literals(45826964L, CAST_ENTRY_POINT)
    calls { params(); returns("Ljava/lang/Object;") }
}

internal val toolbarCompanionProvider = toolbarCastSelection.point {
    literal(45826964L)
    then(within = 40) { literal(CAST_ENTRY_POINT) }
    then(within = 40) { invoke(Opcode.INVOKE_INTERFACE) { params(); returns("Ljava/lang/Object;") } }
}

private val toolbarCompanionController = classTarget("Toolbar Companion controller") {
    method("Toolbar Companion view builder") {
        returns("V")
        params("Landroid/view/MenuItem;", "Landroid/content/Context;")
        literals(getResourceId(ResourceType.STRING, "mdx_accessibility_cast_entry_point_name"))
        calls { name("setActionView") }
    }.method.classDef
}

internal val toolbarCompanionButtonId = method("Toolbar Companion ID") {
    inClass(toolbarCompanionController)
    returns("I")
    params()
    literals(getResourceId(ResourceType.ID, "menu_cast"))
}

internal val toolbarMenuCreate = method("Toolbar menu creation") {
    returns("V")
    paramCount(6)
    param(0, "Landroid/view/Menu;")
    param(1, "Landroid/view/MenuInflater;")
    param(3, "Landroid/util/SparseArray;")
    param(4, "I")
    param(5, "Landroid/content/Context;")
    strings("Unhandled menu item %s")
}
