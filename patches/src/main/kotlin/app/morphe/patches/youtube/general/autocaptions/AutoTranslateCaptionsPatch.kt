/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches/pull/3566
 * https://github.com/MorpheApp/morphe-patches/pull/3754
 * Adapted from https://github.com/itolkien/morphe-universal-captions
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to this code.
 * Modified by lavin33, 2026-12-04
 */

package app.morphe.patches.youtube.general.autocaptions

import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.extensions.InstructionExtensions.getInstruction
import app.morphe.patcher.extensions.InstructionExtensions.removeInstructions
import app.morphe.patcher.extensions.InstructionExtensions.replaceInstruction
import app.morphe.patcher.patch.BytecodePatchContext
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.util.proxy.mutableTypes.MutableField.Companion.toMutable
import app.morphe.patcher.util.findFreeRegister
import app.morphe.patcher.util.matchAllMethodIndicesForEach
import app.morphe.patcher.util.registersUsed
import app.morphe.patches.youtube.utils.settings.ResourceUtils.addPreference
import app.morphe.patches.youtube.utils.extension.sharedExtensionPatch
import app.morphe.patches.youtube.utils.playservice.is_20_21_or_greater
import app.morphe.patches.youtube.utils.settings.settingsPatch
import app.morphe.util.addInstructionsAtControlFlowLabel
import app.morphe.util.cloneMutable
import app.morphe.util.findInstructionIndicesReversedOrThrow
import com.android.tools.smali.dexlib2.AccessFlags
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.instruction.OneRegisterInstruction
import com.android.tools.smali.dexlib2.immutable.ImmutableField

private const val EXTENSION_CLASS =
    "Lapp/morphe/extension/youtube/patches/AutoTranslateCaptionsPatch;"
private const val EXTENSION_CAPTION_TRACK_INTERFACE =
    $$"Lapp/morphe/extension/youtube/patches/AutoTranslateCaptionsPatch$CaptionTrackInterface;"
private const val PREFERRED_CAPTION_TRACK_INTERFACE =
    $$"Lapp/morphe/extension/youtube/patches/PreferredCaptionLanguagePatch$CaptionTrackInterface;"

internal val autoTranslateCaptionsPatch = bytecodePatch(
    description = "Adds an option to add more auto-translate languages and sort the languages by name."
) {
    dependsOn(
        sharedExtensionPatch,
        settingsPatch,
        preferredCaptionLanguagePatch
    )

    execute {
        if (!is_20_21_or_greater) return@execute

        addPreference(arrayOf("PREFERENCE_SCREEN: GENERAL", "SETTINGS: AUTO_TRANSLATE_ADDITIONAL_LANGUAGES"))

        val labelField = CaptionTrackBuilderBuildFingerprint.instructionMatches[0]
            .fieldReference
        val urlField = CaptionTracksManagerAutoTranslateTracksFingerprint.instructionMatches[0]
            .fieldReference

        val setLanguageCodeMethod = CaptionTrackBuilderSetterFingerprint("Null languageCode").method
        val setUrlMethod = CaptionTrackBuilderSetterFingerprint("Null url").method
        val setVssIdMethod = CaptionTrackBuilderSetterFingerprint("Null vssId").method

        val captionTrackType = CaptionTrackBuilderBuildFingerprint.method.returnType
        val originalAudioId = "$captionTrackType->patch_originalAudioId:Ljava/lang/String;"

        // Add interface and helper methods to allow extension code to call obfuscated code.
        mutableClassDefBy(captionTrackType).apply {
            interfaces.add(EXTENSION_CAPTION_TRACK_INTERFACE)
            instanceFields.add(
                ImmutableField(
                    type, "patch_originalAudioId", "Ljava/lang/String;", AccessFlags.PUBLIC.value, null, null, null
                ).toMutable()
            )
            addHelperMethod(
                "patch_getOriginalAudioId",
                "Ljava/lang/String;",
                smali = """
                    iget-object v0, p0, $originalAudioId
                    return-object v0
                """
            )

            // 20.x tracks are an abstract class, and the url field is in the subclass.
            addHelperMethod(
                "patch_getUrl",
                "Ljava/lang/String;",
                smali = """
                    move-object v0, p0
                    check-cast v0, ${urlField.definingClass}
                    iget-object v0, v0, $urlField
                    return-object v0
                """
            )

            addHelperMethod(
                "patch_copyTranslation",
                EXTENSION_CAPTION_TRACK_INTERFACE,
                listOf(
                    "Ljava/lang/String;",
                    "Ljava/lang/String;",
                    "Ljava/lang/String;",
                    "Ljava/lang/CharSequence;"
                ),
                smali = """
                    new-instance v0, ${CaptionTrackBuilderBuildFingerprint.classDef.type}
                    invoke-direct { v0, p0 }, ${CaptionTrackBuilderCopyConstructorFingerprint.method}
                    invoke-virtual { v0, p1 }, $setLanguageCodeMethod
                    invoke-virtual { v0, p2 }, $setUrlMethod
                    invoke-virtual { v0, p3 }, $setVssIdMethod
                    iput-object p4, v0, $labelField
                    invoke-virtual { v0 }, ${CaptionTrackBuilderBuildFingerprint.method}
                    move-result-object v0
                    return-object v0
                """
            )
        }

        attachOriginalAudioId(originalAudioId)

        val directTracks = CaptionTracksManagerDirectTracksFingerprint.method
        val autoTracks = CaptionTracksManagerAutoTranslateTracksFingerprint.method
        // Added by the preferred caption language patch.
        val translationSource = "${directTracks.definingClass}->patch_getTranslationSource()" +
                CaptionTrackBuilderBuildFingerprint.method.returnType
        // Keep both original getters intact. The adapter calls them once and cannot call itself.
        CaptionTracksManagerDirectTracksFingerprint.classDef.addHelperMethod(
            "patch_getAutoTranslateTracks", "Ljava/util/List;", freeRegisters = 3,
            smali = """
                invoke-virtual { p0 }, $autoTracks
                move-result-object v0
                invoke-virtual { p0 }, $directTracks
                move-result-object v1
                invoke-virtual { p0 }, $translationSource
                move-result-object v2
                invoke-static { v0, v1, v2 }, $EXTENSION_CLASS->restoreTranslationTracks(Ljava/util/List;Ljava/util/List;$PREFERRED_CAPTION_TRACK_INTERFACE)Ljava/util/List;
                move-result-object v0
                return-object v0
            """
        )

        val adapter = "${directTracks.definingClass}->patch_getAutoTranslateTracks()Ljava/util/List;"
        // Route the UI getter and the existing preferred-language interface getter through it.
        AutoTranslateTracksCallFingerprint(autoTracks).matchAllMethodIndicesForEach { index ->
            val register = getInstruction(index).registersUsed[0]
            replaceInstruction(index, "invoke-virtual/range { v$register .. v$register }, $adapter")
        }

        // Reuse YouTube's localized option factory and preserve its remaining native checks.
        CaptionTracksManagerTranslationCountFingerprint.apply {
            val countMatch = instructionMatches[1]
            val count = countMatch.getInstruction<OneRegisterInstruction>().registerA
            val result = instructionMatches.last().getInstruction<OneRegisterInstruction>().registerA
            val source = method.findFreeRegister(countMatch.index + 1, count, result)
            method.addInstructions(
                countMatch.index + 1,
                """
                    invoke-virtual/range { p0 .. p0 }, $translationSource
                    move-result-object v$source
                    invoke-static { v$count, v$result, v$source }, $EXTENSION_CLASS->getTranslationCount(ILjava/util/List;$PREFERRED_CAPTION_TRACK_INTERFACE)I
                    move-result v$count
                """
            )
        }

        CaptionTracksManagerAutoTranslateTracksFingerprint.method.apply {
            findInstructionIndicesReversedOrThrow(Opcode.RETURN_OBJECT).forEach { index ->
                val register = getInstruction<OneRegisterInstruction>(index).registerA

                addInstructionsAtControlFlowLabel(
                    index,
                    """
                        invoke-static { v$register }, $EXTENSION_CLASS->addTranslationLanguages(Ljava/util/List;)Ljava/util/List;
                        move-result-object v$register
                    """
                )
            }
        }
    }
}

/**
 * Bind the original audio to the converted direct caption. Look for YouTube's original-audio
 * ID suffix instead of trusting the selected or default audio; either can be a dub.
 */
context(context: BytecodePatchContext)
private fun attachOriginalAudioId(originalAudioId: String) {
    val source = CaptionTracksManagerTranslationSourceFingerprint
    val metadata = source.instructionMatches[0].fieldReference
    val selectedAudio = source.instructionMatches[1].fieldReference
    val audioTrackType = selectedAudio.type
    val convert = source.instructionMatches[12].methodReference
    val audioTracks = CaptionTracksManagerAudioListFingerprint(metadata.type, selectedAudio)
        .instructionMatches[0].fieldReference
    val audioId = context.classDefBy(audioTrackType).instanceFields.single { it.type == "Ljava/lang/String;" }
    val manager = source.classDef
    val originalIdGetter = "${manager.type}->patch_originalAudioId()Ljava/lang/String;"

    manager.addHelperMethod(
        "patch_originalAudioId",
        "Ljava/lang/String;",
        freeRegisters = 4,
        smali = """
            iget-object v0, p0, $metadata
            iget-object v0, v0, $audioTracks
            invoke-interface { v0 }, Ljava/util/List;->iterator()Ljava/util/Iterator;
            move-result-object v0
            const-string v2, ".4"
            :next
            invoke-interface { v0 }, Ljava/util/Iterator;->hasNext()Z
            move-result v3
            if-eqz v3, :missing
            invoke-interface { v0 }, Ljava/util/Iterator;->next()Ljava/lang/Object;
            move-result-object v1
            check-cast v1, $audioTrackType
            iget-object v1, v1, $audioId
            invoke-virtual { v1, v2 }, Ljava/lang/String;->endsWith(Ljava/lang/String;)Z
            move-result v3
            if-eqz v3, :next
            return-object v1
            :missing
            const/4 v0, 0x0
            return-object v0
        """
    )

    // Wrap the converter rather than borrowing a parameter register it may overwrite.
    val converter = manager.methods.single { it.toString() == convert.toString() }
    val original = converter.cloneMutable(name = "patch_convertCaption")
    manager.methods.add(original)
    converter.removeInstructions(0, converter.implementation!!.instructions.size)
    converter.addInstructions(
        0,
        """
            invoke-direct { p0, p1 }, $original
            move-result-object p1
            invoke-virtual { p0 }, $originalIdGetter
            move-result-object p0
            iput-object p0, p1, $originalAudioId
            return-object p1
        """
    )
}
