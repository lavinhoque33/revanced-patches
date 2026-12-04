/*
 * Copyright 2026 Morphe.
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to this code.
 * Modified by lavinhoque33, 2026-12-04.
 */

package app.morphe.patches.youtube.layout.animations

import app.morphe.extension.youtube.patches.bindings.ForceAnimationsPatch
import app.morphe.extension.youtube.settings.GeneralSettings
import app.morphe.extension.youtube.settings.YouTubeSettingsStrings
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
    }
}
