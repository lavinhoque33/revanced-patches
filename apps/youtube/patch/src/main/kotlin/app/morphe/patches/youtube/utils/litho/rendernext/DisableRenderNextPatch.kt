/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to Morphe contributions.
 *
 * Modified by lavin33, 2026-12-04.
 */

package app.morphe.patches.youtube.utils.litho.rendernext

import app.morphe.extension.youtube.patches.bindings.DisableRenderNextPatch
import app.morphe.patches.youtube.utils.compatibility.Constants.YOUTUBE_PACKAGE_NAME
import app.morphe.patches.youtube.utils.playservice.is_20_29_or_greater
import app.morphe.patches.youtube.utils.playservice.is_21_30_or_greater
import app.morphe.patches.youtube.utils.playservice.is_21_35_or_greater
import app.morphe.patches.youtube.utils.playservice.is_21_46_or_greater
import app.morphe.patches.youtube.utils.playservice.is_21_49_or_greater
import app.morphe.patches.youtube.utils.playservice.versionCheckPatch
import app.reseam.patch.PointTarget
import app.reseam.patch.Type
import app.reseam.patch.after
import app.reseam.patch.alwaysReturn
import app.reseam.patch.before
import app.reseam.patch.dex.Opcode
import app.reseam.patch.patch
import app.reseam.patch.point

/**
 * RenderNext (ElementsView) is a Google UI library alternative to Litho, enabled by some A/B tests.
 * Items rendered with it are not seen by the Litho filters and hooks, so it's disabled,
 * except for the elements styled with CSS that Litho cannot style.
 */
val disableRenderNextPatch = patch {
    dependsOn(versionCheckPatch)

    execute {
        // The Litho filter dependency is shared with YouTube Music in this project.
        if (manifest.packageName != YOUTUBE_PACKAGE_NAME) return@execute

        // Do not provide ElementsServices to the section list, required to convert Litho components.
        // The flag is inlined in 21.30+, so it's overridden only where the section list uses it.
        // 21.49+ never provides ElementsServices to the section list.
        if (!is_21_49_or_greater) {
            val renderNextFlag = (if (is_21_30_or_greater) {
                RenderNextPresentContextFeatureFlagFingerprint
            } else {
                RenderNextFeatureFlagFingerprint
            }).all.also { check(it.size < 2) { "RenderNext flag matched ${it.size} methods" } }
                .singleOrNull() ?: return@execute
            renderNextFlag.point { literal(RenderNextFlagLiteral) }.overrideNextResult()
        }

        // Do not present elements with RenderNext, even if the server enables it.
        // An element is RenderNext if the enablement check of its proto
        // or the RenderNext field of its config is true.
        // The elements styled with CSS keep the check, as Litho cannot style them, and they are
        // presented with RenderNext as the stock app does. The other elements are checked as an empty
        // element, so they are never RenderNext.
        val enablementCheck = RenderNextEnablementCheckFingerprint.ref
        if (enablementCheck.proto.startsWith("([B")) {
            // Some versions, such as 20.51 and 21.45, pass the bytes of the element to the check.
            renderNextEnablementChecks(enablementCheck).all.forEach { check ->
                check.captureArgumentAs("element", 0, "[B").before {
                    capture("element").assign(DisableRenderNextPatch.getRenderNextCheckElement(capture("element")))
                }
            }
        } else {
            // The others pass a proto reader created from the bytes, with their length.
            renderNextEnablementCheckReaders(enablementCheck).forEach { reader ->
                reader.captureArgumentAs("element", 0, "[B").captureArgumentAs("length", 2, "I").before {
                    val element = DisableRenderNextPatch.getRenderNextCheckElement(capture("element"))
                    capture("element").assign(element)
                    val length = DisableRenderNextPatch.getRenderNextCheckElementLength(capture("element"))
                    capture("length").assign(length)
                }
            }
        }

        val configRenderNextField = getRenderNextConfigFieldFingerprint(enablementCheck).all
            .map { getRenderNextConfigFieldFingerprintMatch0(it).field().ref }
            .distinct()
            .single()

        // Every read of the config field decides if an element is RenderNext.
        getRenderNextConfigFieldReadFingerprintMatch0(configRenderNextField).forEach { overrideResult() }

        if (is_20_29_or_greater && !is_21_49_or_greater) {
            // Do not convert Litho components to RenderNext.
            // 21.49+ no longer converts them.
            RenderNextTemplateCheckFingerprint.alwaysReturn(false)
        }

        if (is_21_35_or_greater) {
            // Do not open the Home with the page fragment, which renders the whole page with RenderNext
            // if the server sends it as an element. The Home is opened with the browse fragment instead.
            PageFragmentRouteFingerprintMatch1.overrideNextResult()
        }

        if (is_21_46_or_greater) {
            // Do not send the Elements runtime metadata with the requests. With it, the server sends
            // elements materialized by the app from a component template, which can style them with
            // CSS that Litho cannot style.
            ElementsRuntimeMetadataFingerprint.point { literal(ElementsRuntimeMetadataFlagLiteral) }
                .overrideNextResult()
        }
    }
}

/** Overrides the result read by the first `move-result` after the point with false. */
private fun PointTarget.overrideNextResult() = next { opcode(Opcode.MOVE_RESULT) }.overrideResult()

/** Overrides the value the instruction at the point writes with false. */
private fun PointTarget.overrideResult() =
    captureAs("renderNext", Type.Boolean).after { capture("renderNext").assign(bool(false)) }
