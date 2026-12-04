/*
 * Copyright 2026 Morphe.
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to this code.
 * Modified by lavinhoque33, 2026-12-04.
 */

package app.morphe.patches.youtube.layout.font

import app.morphe.extension.youtube.patches.bindings.ForceSystemFontPatch
import app.morphe.extension.youtube.settings.GeneralSettings
import app.morphe.patches.shared.exactFlags
import app.morphe.patches.youtube.YouTubePatchStrings
import app.morphe.patches.youtube.utils.compatibility.Constants.COMPATIBILITY_YOUTUBE
import app.morphe.patches.youtube.utils.extension.sharedExtensionPatch
import app.morphe.patches.youtube.utils.playservice.is_21_32_or_greater
import app.morphe.patches.youtube.utils.playservice.versionCheckPatch
import app.morphe.patches.youtube.utils.settings.YouTubeSettingsPages
import app.morphe.patches.youtube.utils.settings.youtubeSettings
import app.morphe.extension.youtube.settings.YouTubeSettingsStrings
import app.reseam.patch.dex.opcode
import app.reseam.patch.after
import app.reseam.patch.before
import app.reseam.patch.classTarget
import app.reseam.patch.dex.AccessFlags
import app.reseam.patch.dex.Opcode
import app.reseam.patch.dex.methodRef
import app.reseam.patch.dex.returnType
import app.reseam.patch.dex.isSet
import app.reseam.patch.klass
import app.reseam.patch.method
import app.reseam.patch.patch
import app.reseam.patch.point
import app.reseam.patch.settings.section
import app.reseam.patch.types.MethodRef

private const val TYPEFACE = "Landroid/graphics/Typeface;"
private const val CONTEXT = "Landroid/content/Context;"
private const val STRING = "Ljava/lang/String;"

private val registry = method("YouTube typeface registry") {
    exactFlags(AccessFlags.PUBLIC or AccessFlags.FINAL)
    returns(TYPEFACE)
    params(CONTEXT, "I", "I", "I", STRING)
    custom { instructions.any { it.opcode == Opcode.INVOKE_INTERFACE && it.methodRef?.returnType == TYPEFACE } }
}

private val resourceLoader = method("ResourcesCompat font loader") {
    exactFlags(AccessFlags.PUBLIC or AccessFlags.STATIC)
    returns(TYPEFACE)
    stringsContaining("Font resource ID #0x")
    paramCount(7)
    custom {
        parameterTypes.take(4) == listOf(CONTEXT, "I", "Landroid/util/TypedValue;", "I") &&
            parameterTypes[4].startsWith("L") && parameterTypes.takeLast(2) == listOf("Z", "Z")
    }
}

private val fontEnum = classTarget("YouTube Sans and Roboto enum") {
    method("YouTube font enum constants") { strings("YOUTUBE_SANS_REGULAR", "ROBOTO_REGULAR") }.method.classDef
}

private val enumTypeface = method("YouTube font enum getter") {
    inClass(fontEnum)
    exactFlags(AccessFlags.PUBLIC or AccessFlags.FINAL)
    returns(TYPEFACE)
    params(CONTEXT, "I")
}

@Suppress("unused")
val forceSystemFontPatch = patch(YouTubePatchStrings.forceSystemFont) {
    description(YouTubePatchStrings.forceSystemFontDescription)
    compatibleWith(COMPATIBILITY_YOUTUBE)
    dependsOn(sharedExtensionPatch, versionCheckPatch)
    settings(youtubeSettings, section(YouTubeSettingsPages.general,
        YouTubeSettingsStrings.sectionRevancedPreferenceScreenGeneralTitle, GeneralSettings.forceSystemFont))

    execute {
        if (is_21_32_or_greater) {
            registry.point {
                invoke { params(CONTEXT, "I", "I", STRING); returns(TYPEFACE) }
                then { opcode(Opcode.MOVE_RESULT_OBJECT) }
            }.previous { invoke { params(CONTEXT, "I", "I", STRING); returns(TYPEFACE) } }
                .captureArgumentAs("weight", 2).captureArgumentAs("style", 3).captureArgumentAs("fontSettings", 4)
                .next { opcode(Opcode.MOVE_RESULT_OBJECT) }.captureAs("typeface").after {
                    val value = capture("typeface")
                    value.assign(ForceSystemFontPatch.registryTypeface(
                        value, capture("weight"), capture("style"), capture("fontSettings"),
                    ))
                }
        }

        val callbackType = resourceLoader.method.parameterTypes[4]
        val callback = method("ResourcesCompat font delivered callback") {
            inClass(klass(callbackType))
            returns("V")
            params(TYPEFACE)
            custom { !AccessFlags.ABSTRACT.isSet(info.accessFlags) }
        }.method
        val deliver = MethodRef(callbackType, callback.name, "($TYPEFACE)V")
        resourceLoader.before {
            val typeface = ForceSystemFontPatch.resourceTypeface(param(0), param(1), param(3))
            whenNotNull(typeface) {
                whenNotNull(param(4)) { param(4).callVirtual(deliver.definingClass, deliver.name, deliver.proto, typeface) }
                returnValue(typeface)
            }
        }
        enumTypeface.before {
            val typeface = ForceSystemFontPatch.enumTypeface(thisObject, param(1))
            whenNotNull(typeface) { returnValue(typeface) }
        }
    }
}
