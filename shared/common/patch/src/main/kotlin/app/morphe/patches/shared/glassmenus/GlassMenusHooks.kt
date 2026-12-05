/*
 * Modified by lavinhoque33, 2026-12-04.
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches/pull/5107
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to this code.
 */

package app.morphe.patches.shared.glassmenus

import app.morphe.extension.shared.patches.glassmenus.bindings.GlassMenusPatch
import app.morphe.extension.shared.settings.GlassMenusSettings
import app.morphe.extension.shared.settings.SharedSettingsStrings
import app.morphe.patches.shared.drawable.addDrawableColorObserver
import app.morphe.patches.shared.mapping.ResourceType
import app.morphe.patches.shared.mapping.getResourceId
import app.reseam.patch.PatchRuntime
import app.reseam.patch.after
import app.reseam.patch.alwaysReturn
import app.reseam.patch.before
import app.reseam.patch.method
import app.reseam.patch.classTarget
import app.reseam.patch.methods
import app.reseam.patch.points
import app.reseam.patch.settings.SettingsPage
import app.reseam.patch.settings.enabledWhile
import app.reseam.patch.settings.onEnabled
import app.reseam.patch.settings.section

private const val DIALOG = "Landroid/app/Dialog;"
private const val BOTTOM_SHEET = "Lcom/google/android/material/bottomsheet/BottomSheetBehavior;"

private val bottomSheetLayout = methods("Material bottom sheet dialog layout") {
    returns("V")
    params()
    literals(getResourceId(ResourceType.LAYOUT, "design_bottom_sheet_dialog"))
    custom { classDef.fields.any { it.fieldType == BOTTOM_SHEET } }
}

private val fragmentDialogShow = methods("Dialog fragment onStart") {
    returns("V")
    params()
    calls { owner(DIALOG); name("show"); params(); returns("V") }
    calls { owner(DIALOG); name("getWindow") }
    calls { owner("Landroid/view/Window;"); name("getDecorView") }
}.points {
    invokeVirtual { owner(DIALOG); name("show") }
    then(within = 5) { invokeVirtual { owner(DIALOG); name("getWindow") } }
    then(within = 5) { invokeVirtual { owner("Landroid/view/Window;"); name("getDecorView") } }
}

fun glassMenusSettings(parent: SettingsPage, video: Boolean = false) = section(
    SettingsPage(
        "morphe_glass_menus_screen",
        SharedSettingsStrings.morpheGlassMenusScreenTitle,
        parent = parent,
        order = 20,
    ),
    GlassMenusSettings.glassMenus,
    GlassMenusSettings.glassMenusOpacity,
    GlassMenusSettings.glassMenusBlur,
    GlassMenusSettings.glassMenusDim,
    *(if (video) arrayOf(
        GlassMenusSettings.glassSnackbars,
        GlassMenusSettings.glassMenusVideoTint,
        GlassMenusSettings.glassMenusVideoRate,
    ) else emptyArray()),
)

fun PatchRuntime.installGlassMenusHooks(video: Boolean = false): Boolean {
    val layout = bottomSheetLayout.all.singleOrNull()
    val fragment = fragmentDialogShow.all.singleOrNull()
    if (layout == null || fragment == null) {
        val surface = if (layout == null) "Material bottom sheet" else "dialog fragment"
        log.warn("Glass menus: $surface hook is unavailable; menus are unchanged.")
        return false
    }

    val bottomSheet = classTarget("Material bottom sheet dialog") { layout.method.classDef }
    bottomSheet.method("onStart").before { GlassMenusPatch.onBottomSheetStarting(thisObject) }
    bottomSheet.method("onAttachedToWindow").before { GlassMenusPatch.onBottomSheetDialog(thisObject) }

    val dialogShow = fragment
        .previous { invokeVirtual { owner(DIALOG); name("getWindow") } }
        .previous { invokeVirtual { owner(DIALOG); name("show") } }
    val captured = dialogShow.captureArgumentAs("dialog", 0)
    captured.before { GlassMenusPatch.onDialogBeforeShow(capture("dialog")) }
    captured.after { GlassMenusPatch.onDialogShown(capture("dialog")) }

    onEnabled(GlassMenusSettings.glassMenus) { returnValue(GlassMenusPatch.isSupported()) }
    enabledWhile(GlassMenusSettings.glassMenusOpacity, GlassMenusSettings.glassMenus)
    enabledWhile(GlassMenusSettings.glassMenusBlur, GlassMenusSettings.glassMenus)
    enabledWhile(GlassMenusSettings.glassMenusDim, GlassMenusSettings.glassMenus)
    if (video) {
        enabledWhile(GlassMenusSettings.glassSnackbars, GlassMenusSettings.glassMenus)
        enabledWhile(GlassMenusSettings.glassMenusVideoTint, GlassMenusSettings.glassMenus)
        enabledWhile(GlassMenusSettings.glassMenusVideoRate, GlassMenusSettings.glassMenus)
    }
    addDrawableColorObserver(GlassMenusPatch.onLithoBackgroundColor)
    GlassMenusPatch.isPatchIncluded.target.alwaysReturn(true)
    return true
}
