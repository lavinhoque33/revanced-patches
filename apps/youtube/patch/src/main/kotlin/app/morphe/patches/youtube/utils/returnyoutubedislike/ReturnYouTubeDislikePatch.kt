/*
 * Copyright (C) 2022-2026 anddea
 *
 * This file is part of the revanced-patches project:
 * https://github.com/anddea/revanced-patches
 *
 * Original author(s):
 * - anddea (https://github.com/anddea)
 * - inotia00 (https://github.com/inotia00)
 *
 * Licensed under the GNU General Public License v3.0.
 * Modified by lavinhoque33, 2026-12-04.
 *
 * ------------------------------------------------------------------------
 * GPLv3 Section 7 – Additional Terms & Attribution Requirements
 * ------------------------------------------------------------------------
 *
 * This file contains substantial original work by the author(s) listed above.
 *
 * In accordance with Section 7 of the GNU General Public License v3.0,
 * the following additional terms apply to this file:
 *
 * 1. Source Credit Preservation (Section 7(b)): This specific copyright notice
 *    and the list of original authors above must be preserved in any copy
 *    or derivative work. You may add your own copyright notice below it,
 *    but you may not remove the original one.
 *
 * 2. Origin & Modification Marking (Section 7(c)): Modified versions must be
 *    clearly marked as such (e.g., by adding a "Modified by" line or a new
 *    copyright notice) and must not be misrepresented as the original work.
 *
 * 3. Version Control Attribution (Section 7(b)): Any ports or substantial
 *    modifications must retain historical authorship credit in version control
 *    systems (e.g., Git), listing original author(s) appropriately and
 *    modifiers as committers or co-authors.
 *
 * 4. User Interface Attribution (Section 7(b)): Any works containing or
 *    derived from this material must maintain a visible credit or
 *    acknowledgment to the original author(s) within the application's
 *    user interface (e.g., in an "About" or "Credits" section).
 */

package app.morphe.patches.youtube.utils.returnyoutubedislike

import app.morphe.extension.shared.settings.preference.bindings.UrlLink
import app.morphe.patches.shared.litho.relayout.lithoRelayoutPatch
import app.reseam.patch.redirectTo
import app.morphe.extension.youtube.patches.utils.bindings.ReturnYouTubeDislikePatch
import app.morphe.extension.youtube.settings.ReturnYouTubeDislikeSettings
import app.morphe.patches.shared.overrideLiteralResult
import app.morphe.patches.shared.overrideResult
import app.morphe.patches.shared.textcomponent.hookTextComponent
import app.morphe.patches.shared.textcomponent.textComponentPatch
import app.morphe.patches.youtube.utils.compatibility.Constants.COMPATIBILITY_YOUTUBE
import app.morphe.patches.youtube.utils.componentlist.hookElementList
import app.morphe.patches.youtube.utils.componentlist.lazilyConvertedElementHookPatch
import app.morphe.patches.youtube.utils.fix.litho.lithoLayoutPatch
import app.morphe.patches.youtube.utils.patch.PatchList.RETURN_YOUTUBE_DISLIKE
import app.morphe.patches.youtube.utils.playservice.is_18_49_or_greater
import app.morphe.patches.youtube.utils.playservice.is_20_07_or_greater
import app.morphe.patches.youtube.utils.playservice.versionCheckPatch
import app.morphe.patches.youtube.utils.proto.elementProtoParserHookPatch
import app.morphe.patches.youtube.utils.proto.hookElement
import app.morphe.extension.youtube.patches.utils.bindings.ReturnYouTubeDislikeVideoDetailsPatch
import app.morphe.patches.youtube.utils.rollingNumberTextViewAnimationUpdateFingerprint
import app.morphe.patches.youtube.utils.rollingNumberTextViewFingerprint
import app.morphe.patches.youtube.utils.settings.SettingsRows
import app.morphe.patches.youtube.utils.settings.settingsPatch
import app.morphe.patches.youtube.utils.settings.youtubeSettings
import app.morphe.patches.youtube.video.information.videoInformationPatch
import app.morphe.patches.youtube.video.videoid.hookPlayerResponseVideoId
import app.morphe.patches.youtube.video.videoid.hookVideoId
import app.morphe.patches.youtube.player.action.videoActionBarLayoutPatch
import app.reseam.patch.after
import app.reseam.patch.before
import app.reseam.patch.dex.Opcode
import app.reseam.patch.dex.fieldRef
import app.reseam.patch.dex.opcode
import app.reseam.patch.reserveLocal
import app.reseam.patch.dex.invokeRegisters
import app.reseam.patch.dex.methodRef
import app.reseam.patch.dex.regA
import app.reseam.patch.dex.typeRef
import app.reseam.patch.field
import app.reseam.patch.methodTarget
import app.reseam.patch.patch
import app.reseam.patch.point
import app.reseam.patch.points
import app.reseam.patch.settings.onAction

internal val returnYouTubeDislikeRollingNumberPatch = patch {
    dependsOn(versionCheckPatch)

    execute {
        if (!is_18_49_or_greater) {
            return@execute
        }

        val rollingNumberClass = RollingNumberSetterFingerprintMatch0.instruction.typeRef!!
        val charSequenceField = methodTarget("rollingNumberConstructor") {
            bytecode.findClass(rollingNumberClass)!!.directMethods.first { it.name == "<init>" }
        }.point { opcode(Opcode.IPUT_OBJECT) }.instruction.fieldRef
        // Preserve the conversion context before the stock method reuses its parameter register.
        val context = RollingNumberSetterFingerprint.reserveLocal("rydContext", "Ljava/lang/Object;")
        RollingNumberSetterFingerprint.before { local(context).assign(param(1)) }
        RollingNumberSetterFingerprintMatch0.next {
            where { opcode == Opcode.IGET_OBJECT && fieldRef == charSequenceField }
        }.captureAs("countText", "Ljava/lang/String;").after {
            capture("countText").assign(ReturnYouTubeDislikePatch.onRollingNumberLoaded(
                local(context), capture("countText"),
            ))
        }

        for (target in arrayOf(RollingNumberMeasureAnimatedTextFingerprint, RollingNumberMeasureStaticLabelFingerprint)) {
            target.before {
                val text = paramOfType("Ljava/lang/String;")
                text.assign(ReturnYouTubeDislikePatch.rollingNumberTextForMeasure(text))
            }
        }

        // Rolling Number text views use the measured width of the raw string for layout.
        // Modify the measure text calculation to include the left drawable separator if needed.
        val width = RollingNumberMeasureAnimatedTextFingerprintMatch4.previous { opcode(Opcode.ADD_FLOAT_2ADDR) }
        val widthRegister = checkNotNull(width.instruction.regA)
        // Read the accumulated width at the first use after the loop, including an empty string.
        width.next { opcode(Opcode.GOTO) }
            .next {
                where {
                    (opcode == Opcode.RETURN && regA == widthRegister) ||
                        (methodRef?.definingClass == "Ljava/lang/Math;" &&
                            methodRef?.name == "max" &&
                            invokeRegisters?.firstOrNull() == widthRegister)
                }
            }
            .captureArgumentAs("measuredTextWidth", 0, "F")
            .before {
                capture("measuredTextWidth").assign(
                    ReturnYouTubeDislikePatch.onRollingNumberMeasured(paramOfType("Ljava/lang/String;"), capture("measuredTextWidth")),
                )
            }

        RollingNumberMeasureStaticLabelFingerprintMatch0
            .next { opcode(Opcode.MOVE_RESULT) }
            .overrideResult { ReturnYouTubeDislikePatch.onRollingNumberMeasured(paramOfType("Ljava/lang/String;"), it) }

        // The rolling number Span is missing styling since it's initially set as a String.
        // Modify the UI text view and use the styled like/dislike Span.
        for ((target, renderer) in arrayOf(
            rollingNumberTextViewFingerprint to ReturnYouTubeDislikePatch.bindRollingNumber,
            rollingNumberTextViewAnimationUpdateFingerprint to ReturnYouTubeDislikePatch.updateRollingNumber,
        )) {
            target.points { invokeVirtual { name("setText"); params("Ljava/lang/CharSequence;") } }.all
                .also { check(it.isNotEmpty()) { "No rolling number setText call in $target" } }
                .forEach { it.redirectTo(renderer) }
        }
    }
}

private val rows = SettingsRows()

@Suppress("unused")
val returnYouTubeDislikePatch = patch(RETURN_YOUTUBE_DISLIKE.title) {
    description(RETURN_YOUTUBE_DISLIKE.summary)
    compatibleWith(COMPATIBILITY_YOUTUBE)

    dependsOn(
        settingsPatch,
        returnYouTubeDislikeRollingNumberPatch,
        textComponentPatch,
        lithoLayoutPatch,
        lithoRelayoutPatch,
        videoActionBarLayoutPatch,
        videoInformationPatch,
        lazilyConvertedElementHookPatch,
        elementProtoParserHookPatch,
    )

    settings(youtubeSettings) { rows.sections() }

    execute {
        // Hook the endpoint parser instead of three endpoint methods. Playlist actions use the
        // same endpoint names but omit the video ID, so passing both values lets the extension
        // reject them without generating incorrect RYD requests.
        val endpointServiceNameField = EndpointServiceNameFingerprintMatch1.field("endpointServiceNameField")
        val likeEndpointParserClass = DislikeFingerprint.method.classDef.superclass!!
        val videoIdField = requestParameterCheckFingerprintMatch2(
            requestParameterCheckFingerprint(likeEndpointParserClass)
        ).field("videoIdField")

        likeEndpointParserFingerprintMatch1(
            likeEndpointParserFingerprint(likeEndpointParserClass),
            likeEndpointParserClass,
        ).captureAs("likeEndpointTarget", videoIdField.owner).after {
            ReturnYouTubeDislikePatch.sendVote(
                thisObject.field(endpointServiceNameField),
                capture("likeEndpointTarget").field(videoIdField),
            )
        }

        hookDislikePill()
        hookSegmentedCountResolution()
        hookTextComponent(ReturnYouTubeDislikePatch.onLithoTextLoaded)
        hookElementList(ReturnYouTubeDislikePatch.onLazilyConvertedElementLoaded)
        hookElement(ReturnYouTubeDislikeVideoDetailsPatch.addDislikesRow)

        // region Inject newVideoLoaded event handler to update dislikes when a new video is loaded
        hookVideoId(ReturnYouTubeDislikePatch.newVideoLoaded)

        // Hook the player response video id, to start loading RYD sooner in the background.
        hookPlayerResponseVideoId(ReturnYouTubeDislikePatch.preloadVideoId)

        // endregion

        if (is_20_07_or_greater) {
            // Turn off a/b flag that enables new code for creating litho spans.
            // If enabled then the litho text span hook is never called.
            // Target code is very obfuscated and exactly what the code does is not clear.
            TextComponentFeatureFlagFingerprint.point { literal(LITHO_NEW_TEXT_COMPONENT_FEATURE_FLAG) }
                .overrideLiteralResult { bool(false) }
        }

        // region add settings

        rows.addPreference(
            arrayOf(
                "PREFERENCE_SCREEN: RETURN_YOUTUBE_DISLIKE"
            )
        )
        onAction(ReturnYouTubeDislikeSettings.rydAttribution) {
            UrlLink.open(activity, string("https://returnyoutubedislike.com"))
        }
        RETURN_YOUTUBE_DISLIKE.markIncluded()

        // endregion
    }
}
