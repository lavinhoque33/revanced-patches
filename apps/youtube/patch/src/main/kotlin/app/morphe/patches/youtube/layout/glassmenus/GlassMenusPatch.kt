/*
 * Modified by lavinhoque33, 2026-12-04.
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
import app.morphe.patches.youtube.utils.compatibility.Constants.COMPATIBILITY_YOUTUBE
import app.morphe.patches.youtube.utils.resourceid.sharedResourceIdPatch
import app.morphe.patches.youtube.utils.settings.YouTubeSettingsPages
import app.morphe.patches.youtube.utils.settings.settingsPatch
import app.morphe.patches.youtube.utils.settings.youtubeSettings
import app.reseam.patch.after
import app.reseam.patch.dex.AccessFlags
import app.reseam.patch.dex.Opcode
import app.reseam.patch.dex.methodRef
import app.reseam.patch.dex.parameterTypes
import app.reseam.patch.RunList
import app.reseam.patch.PatchRuntime
import app.reseam.patch.methods
import app.reseam.patch.patch
import app.reseam.patch.points
import app.reseam.patch.klass

private const val VIEW = "Landroid/view/View;"
private const val FRAME_LAYOUT = "Landroid/widget/FrameLayout;"
private const val POPUP_WINDOW = "Landroid/widget/PopupWindow;"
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

private fun PatchRuntime.hookLandscapePlayerSheets() {
    val gear = gearController.all.singleOrNull()?.instruction?.methodRef?.definingClass
    val hierarchy = generateSequence(gear?.let(bytecode::findClass)) { owner ->
        owner.superclass?.let(bytecode::findClass)
    }
    val creator = hierarchy.firstNotNullOfOrNull { owner ->
        methods("Landscape player sheet root") {
            inClass(klass(owner.descriptor))
            returns(VIEW)
            params(*fragmentParams)
            calls { owner(FRAME_LAYOUT); name("<init>") }
            calls { owner(FRAME_LAYOUT); name("setOnApplyWindowInsetsListener") }
            calls { owner(FRAME_LAYOUT); name("addView"); params(VIEW) }
        }.all.singleOrNull()
    }
    if (creator == null) {
        log.warn("Glass menus: landscape player sheet hook is unavailable; keeping their existing presentation.")
        return
    }
    creator.after { GlassMenusPatch.markLandscapePlayerSheetView(result) }
}

private val installed = RunList<Unit>()

@Suppress("unused")
val glassMenusPatch = patch(YouTubePatchStrings.glassMenus) {
    description(YouTubePatchStrings.glassMenusDescription)
    compatibleWith(COMPATIBILITY_YOUTUBE)
    dependsOn(settingsPatch, sharedResourceIdPatch, drawableColorHookPatch, snackBarComponentsBytecodePatch)

    settings(youtubeSettings) { installed.values.map { glassMenusSettings(YouTubeSettingsPages.general, video = true) } }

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
        BottomUiContainerFingerprintMatch0.captureArgumentAs("snackbar", 1).after {
            SnackBarPatch.onSnackBarAdded(capture("snackbar"))
        }
        installed.add(Unit)
    }
}
