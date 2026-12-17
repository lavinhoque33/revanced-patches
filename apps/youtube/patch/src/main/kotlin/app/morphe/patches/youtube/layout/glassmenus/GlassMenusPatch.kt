/*
 * Modified by lavinhoque33, 2026-12-05.
 * Modified by lavin33, 2026-12-04.
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches/pull/5107
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to this code.
 */

package app.morphe.patches.youtube.layout.glassmenus

import app.morphe.extension.shared.patches.glassmenus.bindings.GlassMenusPatch
import app.morphe.extension.youtube.patches.general.bindings.SnackBarPatch
import app.morphe.patches.youtube.YouTubePatchStrings
import app.morphe.patches.youtube.general.snackbar.BottomUiContainerFingerprintMatch0
import app.morphe.patches.youtube.general.snackbar.snackBarComponentsBytecodePatch
import app.morphe.patches.shared.drawable.drawableColorHookPatch
import app.morphe.patches.shared.exactFlags
import app.morphe.patches.shared.glassmenus.glassMenusSettings
import app.morphe.patches.shared.glassmenus.installGlassMenusHooks
import app.morphe.patches.shared.mapping.ResourceType
import app.morphe.patches.shared.mapping.getResourceId
import app.morphe.patches.shared.mapping.hasResourceId
import app.morphe.patches.youtube.utils.compatibility.Constants.COMPATIBILITY_YOUTUBE
import app.morphe.patches.youtube.utils.resourceid.sharedResourceIdPatch
import app.morphe.patches.youtube.utils.settings.YouTubeSettingsPages
import app.morphe.patches.youtube.utils.settings.settingsPatch
import app.morphe.patches.youtube.utils.settings.youtubeSettings
import app.reseam.patch.after
import app.reseam.patch.dex.AccessFlags
import app.reseam.patch.dex.Opcode
import app.reseam.patch.dex.fieldRef
import app.reseam.patch.dex.invokeRegisters
import app.reseam.patch.dex.methodRef
import app.reseam.patch.dex.opcode
import app.reseam.patch.dex.parameterTypes
import app.reseam.patch.dex.returnType
import app.reseam.patch.RunList
import app.reseam.patch.PatchRuntime
import app.reseam.patch.methods
import app.reseam.patch.patch
import app.reseam.patch.points
import app.reseam.patch.klass
import app.reseam.patch.MethodTarget
import app.reseam.patch.PointTarget
import app.reseam.patch.types.FieldRef
import app.reseam.patch.types.MethodRef

private const val VIEW = "Landroid/view/View;"
private const val FRAME_LAYOUT = "Landroid/widget/FrameLayout;"
private const val POPUP_WINDOW = "Landroid/widget/PopupWindow;"
private const val LIST_POPUP_WINDOW = "Landroid/widget/ListPopupWindow;"
private const val SHOW_AS_DROP_DOWN_PROTO = "(Landroid/view/View;III)V"
private const val SORT_MENU_ANCHOR_MODEL = "sort_menu_anchor_model"
/** The top-end gravity that the Sort button gives its popup. */
private const val SORT_POPUP_GRAVITY = 0x800035L
private val fragmentParams = arrayOf("Landroid/view/LayoutInflater;", "Landroid/view/ViewGroup;", "Landroid/os/Bundle;")

private val addToPlaylistView = methods("Add to playlist view") {
    returns(VIEW)
    params(*fragmentParams)
    literals(getResourceId(ResourceType.LAYOUT, "playlist_add_to_fragment"))
}

private val popupWindowFlyouts = methods("Popup window flyouts") {
    exactFlags(AccessFlags.PUBLIC or AccessFlags.FINAL)
    returns("V")
    params()
    calls { owner(POPUP_WINDOW); name("setOnDismissListener") }
}.points {
    invokeVirtual { owner(POPUP_WINDOW); name("showAtLocation"); params(VIEW, "I", "I", "I") }
}

/**
 * The dropdown of the Shorts header and the menus anchored to a view are shown as a ListPopupWindow: its gravity
 * and anchor are set, and then it is shown. The sequence is small and close together in every version.
 */
private val listPopupWindowShows = methods("List popup window show") {
    returns("V")
    calls { owner(LIST_POPUP_WINDOW); name("setDropDownGravity"); params("I") }
    calls { owner(LIST_POPUP_WINDOW); name("setAnchorView"); params(VIEW) }
    calls { owner(LIST_POPUP_WINDOW); name("show"); params(); returns("V") }
}.points {
    invokeVirtual { owner(LIST_POPUP_WINDOW); name("setDropDownGravity"); params("I") }
    then(within = 5) { invokeVirtual { owner(LIST_POPUP_WINDOW); name("setAnchorView"); params(VIEW) } }
    then(within = 5) { invokeVirtual { owner(LIST_POPUP_WINDOW); name("show"); params(); returns("V") } }
}

/**
 * The Sort button of the comments (Shorts and regular videos) opens an AppCompat list popup. That class is shared by
 * spinners and other menus, so only the Sort button's click handler is found, by the anchor model it reads, the
 * view tag read for it and the top-end gravity it gives the popup.
 */
private val sortCommentsClicks = methods("Sort comments click") {
    name("onClick")
    returns("V")
    params(VIEW)
    literals(getResourceId(ResourceType.ID, SORT_MENU_ANCHOR_MODEL), SORT_POPUP_GRAVITY)
    calls { name("getTag"); params("I") }
}

private val gearController = methods("Landscape player gear controller") {
    returns("V")
    params(VIEW, "I", "Ljava/util/Set;")
    literals(400)
    calls { name("getSupportFragmentManager"); params() }
}.points {
    invoke { name("getSupportFragmentManager"); params() }
    then(within = 3) {
        opcode(Opcode.INVOKE_VIRTUAL)
        where { methodRef?.let { it.parameterTypes.size == 2 && it.parameterTypes[1] == "Ljava/lang/String;" } == true }
    }
}

/**
 * The Gear fragment is the one created before its arguments are set. The call that shows it has the class
 * that declares the method in 21.49+, which is not the Gear fragment.
 */
private fun gearFragmentClass(show: PointTarget): String? {
    val code = show.method.method.instructions
    val setArguments = code.indexOfFirst { instruction ->
        instruction.methodRef?.let {
            it.returnType == "V" && it.parameterTypes.size == 2 && it.parameterTypes[0].startsWith("L") &&
                it.parameterTypes[1] == "Lcom/google/protobuf/MessageLite;"
        } == true
    }
    if (setArguments < 0) return null

    return (setArguments - 1 downTo maxOf(0, setArguments - 4)).firstNotNullOfOrNull { index ->
        code[index].takeIf { it.opcode == Opcode.INVOKE_DIRECT }?.methodRef
            ?.takeIf { it.name == "<init>" && it.parameterTypes.isEmpty() }?.definingClass
    }
}

private fun PatchRuntime.hookLandscapePlayerSheets() {
    val gear = gearController.all.singleOrNull()?.let(::gearFragmentClass)
    val hierarchy = generateSequence(gear?.let(bytecode::findClass)) { owner ->
        owner.superclass?.let(bytecode::findClass)
    }
    val creator = hierarchy.firstNotNullOfOrNull { owner ->
        methods("Landscape player sheet root") {
            inClass(klass(owner.descriptor))
            returns(VIEW)
            params(*fragmentParams)
            calls { owner(FRAME_LAYOUT); name("<init>") }
            // The window insets listener is set with a static helper in 21.49+, so it is not matched.
            calls { owner(FRAME_LAYOUT); name("addView"); params(VIEW) }
        }.all.singleOrNull()
    }
    if (creator == null) {
        log.warn("Glass menus: landscape player sheet hook is unavailable; keeping their existing presentation.")
        return
    }
    creator.after { GlassMenusPatch.markLandscapePlayerSheetView(result) }
}

/**
 * The extension receives each list popup right after it is shown, when its list and the window around it exist but
 * the first traversal has not drawn. A version that has no such call keeps its dropdown menus unchanged.
 */
private fun PatchRuntime.hookListPopupWindows() {
    // The sequence reports one show call of a method, and a method can show its popup at several places:
    // YouTube 21.13.164 shows its anchored list popup from two places in one method.
    val methods = listPopupWindowShows.all.map { it.method }.distinctBy { it.descriptor }
    if (methods.isEmpty()) {
        log.warn("Glass menus: list popup hook is unavailable; dropdown menus are unchanged.")
        return
    }

    methods.flatMap { method ->
        method.points("Every list popup show") {
            invokeVirtual { owner(LIST_POPUP_WINDOW); name("show"); params(); returns("V") }
        }.all
    }.forEach { show ->
        show.captureArgumentAs("listPopup", 0).after { GlassMenusPatch.onListPopupWindow(capture("listPopup")) }
    }
}

/** Where the Sort button's click handler shows its popup, and the field of the popup class that holds the popup. */
private class SortPopupShow(val call: MethodRef, val popupField: FieldRef)

/**
 * The PopupWindow field of the class a no-argument call shows its popup from, or null when the call shows none.
 * The class is the one of the call, whose method shows the popup window as a dropdown.
 */
private fun PatchRuntime.popupFieldShownBy(call: MethodRef): FieldRef? {
    val body = bytecode.findClass(call.definingClass)?.methods
        ?.firstOrNull { it.name == call.name && it.parameterTypes.isEmpty() }
        ?.instructions ?: return null

    val showsAsDropDown = body.any {
        it.methodRef?.let { ref ->
            ref.definingClass == POPUP_WINDOW && ref.name == "showAsDropDown" && ref.proto == SHOW_AS_DROP_DOWN_PROTO
        } == true
    }
    if (!showsAsDropDown) return null

    return body.mapNotNull { it.fieldRef }
        .filter { it.definingClass == call.definingClass && it.fieldType == POPUP_WINDOW }
        .distinctBy { it.name }
        .singleOrNull()
}

private fun PatchRuntime.findSortPopupShow(click: MethodTarget): SortPopupShow? {
    for (instruction in click.method.instructions) {
        val call = instruction.methodRef ?: continue
        if (call.returnType != "V" || call.parameterTypes.isNotEmpty() || instruction.invokeRegisters?.size != 1) {
            continue
        }

        val popupField = popupFieldShownBy(call)
        if (popupField != null) return SortPopupShow(call, popupField)
    }
    return null
}

private fun PatchRuntime.warnSortCommentsPopupUnavailable() {
    log.warn("Glass menus: Sort comments popup hook is unavailable; the popup is unchanged.")
}

/**
 * The extension receives the Sort comments popup right after the click handler shows it. The handler is the only
 * place hooked: the AppCompat popup class is shared with menus that stay unchanged. The popup window is read from
 * the field of the class that shows it, found by its type.
 */
private fun PatchRuntime.hookSortCommentsPopup() {
    val click = if (hasResourceId(ResourceType.ID, SORT_MENU_ANCHOR_MODEL)) {
        sortCommentsClicks.all.singleOrNull()
    } else {
        null
    }
    val show = click?.let { findSortPopupShow(it) }
    if (click == null || show == null) return warnSortCommentsPopupUnavailable()

    val point = click.points("Sort comments popup show") { where { methodRef == show.call } }.all.firstOrNull()
        ?: return warnSortCommentsPopupUnavailable()

    point.captureArgumentAs("sortPopupOwner", 0).after {
        GlassMenusPatch.onMenuPopupWindow(capture("sortPopupOwner").field(show.popupField))
    }
}

private val installed = RunList<Unit>()

@Suppress("unused")
val glassMenusPatch = patch(YouTubePatchStrings.glassMenus) {
    description(YouTubePatchStrings.glassMenusDescription)
    compatibleWith(COMPATIBILITY_YOUTUBE)
    dependsOn(settingsPatch, sharedResourceIdPatch, drawableColorHookPatch, snackBarComponentsBytecodePatch)

    settings(youtubeSettings) {
        installed.values.map { glassMenusSettings(YouTubeSettingsPages.general, video = true) }
    }

    execute {
        val playlist = addToPlaylistView.all.singleOrNull()
        val popups = popupWindowFlyouts.all
        if (playlist == null || popups.isEmpty()) {
            val surface = if (playlist == null) "Save to playlist view" else "popup window"
            log.warn("Glass menus: $surface hook is unavailable; menus are unchanged.")
            return@execute
        }
        if (!installGlassMenusHooks(video = true)) return@execute

        playlist.after { GlassMenusPatch.onAddToPlaylistView(result) }
        popups.forEach {
            it.captureArgumentAs("popup", 0).after { GlassMenusPatch.onPopupWindow(capture("popup")) }
        }
        hookLandscapePlayerSheets()
        hookListPopupWindows()
        hookSortCommentsPopup()
        BottomUiContainerFingerprintMatch0.captureArgumentAs("snackbar", 1).after {
            SnackBarPatch.onSnackBarAdded(capture("snackbar"))
        }
        installed.add(Unit)
    }
}
