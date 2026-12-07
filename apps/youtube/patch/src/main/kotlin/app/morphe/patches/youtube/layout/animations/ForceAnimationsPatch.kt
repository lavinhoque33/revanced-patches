/*
 * Copyright 2026 Morphe.
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to this code.
 * Modified by lavinhoque33, 2026-12-04.
 */

package app.morphe.patches.youtube.layout.animations

import app.morphe.extension.youtube.patches.bindings.ForceAnimationsPatch
import app.morphe.extension.youtube.settings.GeneralSettings
import app.morphe.extension.youtube.settings.YouTubeSettingsStrings
import app.morphe.patches.shared.copyResources
import app.morphe.patches.shared.inlinedFeatureFlagReads
import app.morphe.patches.shared.overrideResult
import app.morphe.patches.youtube.YouTubePatchStrings
import app.morphe.patches.youtube.utils.compatibility.Constants.COMPATIBILITY_YOUTUBE
import app.morphe.patches.youtube.utils.extension.sharedExtensionPatch
import app.morphe.patches.youtube.utils.playservice.is_20_41_or_greater
import app.morphe.patches.youtube.utils.playservice.is_20_49_or_greater
import app.morphe.patches.youtube.utils.playservice.versionCheckPatch
import app.morphe.patches.youtube.utils.settings.YouTubeSettingsPages
import app.morphe.patches.youtube.utils.settings.youtubeSettings
import app.reseam.patch.dex.opcode
import app.reseam.patch.ExtMethod
import app.reseam.patch.after
import app.reseam.patch.dex.Opcode
import app.reseam.patch.dex.methodRef
import app.reseam.patch.dex.parameterTypes
import app.reseam.patch.dex.returnType
import app.reseam.patch.klass
import app.reseam.patch.method
import app.reseam.patch.methods
import app.reseam.patch.patch
import app.reseam.patch.point
import app.reseam.patch.PatchRuntime
import app.reseam.patch.before
import app.reseam.patch.points
import app.reseam.patch.settings.section

private val animationDecision = method("Adaptive animation decision") {
    strings("#getAnimationDecisionForCategory: no category provided")
    paramCount(1)
    custom { returnType.startsWith("L") && parameterTypes[0].startsWith("L") }
}

private fun overrideAnimationFlag(flag: Long, hook: ExtMethod) {
    val inlined = inlinedFeatureFlagReads(flag).all
    if (inlined.isNotEmpty()) {
        inlined.forEach { it.overrideResult { original -> call(hook, original) } }
        return
    }
    methods("Animation flag $flag") { literals(flag) }.points {
        literal(flag)
        then(within = 5) { invoke { returns("Z") } }
        then { opcode(Opcode.MOVE_RESULT) }
    }.all.forEach { it.overrideResult { original -> call(hook, original) } }
}

private const val POPUP_WINDOW = "Landroid/widget/PopupWindow;"
private const val FLOATING_MENU_ANIMATION_STYLE = "morphe_floating_menu_animation"
private const val FLOATING_MENU_EXIT_ANIMATION = "morphe_floating_menu_exit"

/**
 * Creates and shows the popup window of a floating menu, such as the menu of a feed video on a tablet.
 * Matches 1 method on 20.05 and 2 methods on 21.13 - 21.45 (a newer version of the menu).
 */
private val floatingMenuPopupShows = methods("Floating menu popup show") {
    returns("V")
    params()
    calls { owner(POPUP_WINDOW); name("<init>"); params("Landroid/content/Context;") }
    calls { owner(POPUP_WINDOW); name("showAtLocation"); params("Landroid/view/View;", "I", "I", "I") }
    calls { owner(POPUP_WINDOW); name("setOnDismissListener") }
}.points {
    invokeVirtual { owner(POPUP_WINDOW); name("showAtLocation"); params("Landroid/view/View;", "I", "I", "I") }
}

/**
 * Adds the exit animation of the floating menus, and the window animation style that holds it.
 * The style is only used by the popups of the floating menus, when the animations are always on.
 * The system window animation style has no items, so it is the same as a style without a parent.
 */
private fun PatchRuntime.addFloatingMenuResources() {
    resources.copyResources("youtube/animations", "anim", "$FLOATING_MENU_EXIT_ANIMATION.xml")
    resources.style(FLOATING_MENU_ANIMATION_STYLE, "@android:style/Animation") {
        this["android:windowExitAnimation"] = "@anim/$FLOATING_MENU_EXIT_ANIMATION"
    }
}

/**
 * The extension gets each floating menu popup twice: before it is shown, to give it its animation style, and
 * right after, to fade and zoom its views in. The calls sit around the first show call of each method, which the
 * glass menus hook as well. A version without the menus keeps them unchanged.
 */
private fun PatchRuntime.hookFloatingMenus() {
    val shows = floatingMenuPopupShows.all
    if (shows.size !in 1..2) {
        log.warn("Force animations: the floating menu hook is unavailable; the menus are not animated.")
        return
    }

    addFloatingMenuResources()

    shows.forEach { show ->
        show.captureArgumentAs("popup", 0).before {
            ForceAnimationsPatch.setFloatingMenuAnimation(capture("popup"))
        }
        show.captureArgumentAs("popup", 0).after {
            ForceAnimationsPatch.onFloatingMenuShown(capture("popup"))
        }
    }
}

@Suppress("unused")
val forceAnimationsPatch = patch(YouTubePatchStrings.forceAnimations) {
    description(YouTubePatchStrings.forceAnimationsDescription)
    compatibleWith(COMPATIBILITY_YOUTUBE)
    dependsOn(sharedExtensionPatch, versionCheckPatch)
    settings(youtubeSettings, section(YouTubeSettingsPages.general,
        YouTubeSettingsStrings.sectionRevancedPreferenceScreenGeneralTitle, GeneralSettings.forceAnimations))

    execute {
        val decisionType = animationDecision.method.returnType
        animationDecision.after { result.assign(ForceAnimationsPatch.getAnimationDecision(result).cast(decisionType)) }
        overrideAnimationFlag(45694309L, ForceAnimationsPatch.useAnimationDecision)
        if (is_20_41_or_greater) overrideAnimationFlag(45728204L, ForceAnimationsPatch.useAnimationDecision)
        if (is_20_49_or_greater) overrideAnimationFlag(45744104L, ForceAnimationsPatch.useFlowLayoutWatchPanel)

        val enter = resources.id("anim", "horizontal_enter_fragment_animation")
        val reverse = resources.id("anim", "horizontal_reverse_enter_fragment_animation")
        val pageType = if (enter != null && reverse != null) {
            methods("Page transition enter animation") { literals(enter.toLong(), reverse.toLong()) }.all
                .singleOrNull()?.method?.instructions?.firstOrNull { instruction ->
                    instruction.opcode == Opcode.INVOKE_STATIC &&
                        instruction.methodRef?.let { it.returnType == "I" &&
                            it.parameterTypes.singleOrNull()?.startsWith("L") == true } == true
                }?.methodRef
        } else null
        if (pageType == null) {
            log.warn("Force animations cannot override the page animation type on this version.")
        } else {
            method("Page animation type") {
                inClass(klass(pageType.definingClass))
                name(pageType.name)
                params(*pageType.parameterTypes.toTypedArray())
                returns("I")
            }.after { result.assign(ForceAnimationsPatch.pageAnimationType(result)) }
        }

        // The floating menus, such as the menu of a feed video on a tablet, are shown without an animation.
        // When the animations are always on they fade and zoom in and out.
        hookFloatingMenus()
    }
}
