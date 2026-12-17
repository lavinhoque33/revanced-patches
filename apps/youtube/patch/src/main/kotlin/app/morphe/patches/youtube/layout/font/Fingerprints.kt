/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches/pull/3579
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to this code.
 * Ported to RVX by lavinhoque33, 2026-10-15.
 * Modified by lavinhoque33, 2026-12-04.
 * Modified by lavin33, 2026-12-04.
 */

package app.morphe.patches.youtube.layout.font

import app.morphe.patches.shared.exactFlags
import app.reseam.patch.classTarget
import app.reseam.patch.dex.AccessFlags
import app.reseam.patch.dex.Method
import app.reseam.patch.dex.Opcode
import app.reseam.patch.dex.isSet
import app.reseam.patch.dex.methodRef
import app.reseam.patch.dex.opcode
import app.reseam.patch.dex.parameterTypes
import app.reseam.patch.dex.returnType
import app.reseam.patch.method
import app.reseam.patch.methods
import app.reseam.patch.types.MethodRef

internal const val TYPEFACE = "Landroid/graphics/Typeface;"
internal const val CONTEXT = "Landroid/content/Context;"
internal const val STRING = "Ljava/lang/String;"

/** Registry fallback that maps the numeric provider after the font provider lookup to its family name. */
internal fun Method.registryFamilyName(): MethodRef? {
    val lookup = instructions.indexOfFirst {
        it.opcode == Opcode.INVOKE_INTERFACE && it.methodRef?.let { ref ->
            ref.parameterTypes == listOf(CONTEXT, "I", "I", STRING) && ref.returnType == TYPEFACE
        } == true
    }
    if (lookup < 0) return null

    return instructions.drop(lookup + 1).firstNotNullOfOrNull { instruction ->
        instruction.methodRef?.takeIf {
            instruction.opcode == Opcode.INVOKE_STATIC && it.parameterTypes == listOf("I") && it.returnType == STRING
        }
    }
}

/** YouTube's typeface registry, introduced in 21.32: context, type, weight, style, font settings. */
internal val TypefaceRegistryFingerprint = methods("TypefaceRegistryFingerprint") {
    exactFlags(AccessFlags.PUBLIC or AccessFlags.FINAL)
    returns(TYPEFACE)
    params(CONTEXT, "I", "I", "I", STRING)
    custom { registryFamilyName() != null }
}

/** Typography token that records both the legacy and Marquee weights. */
internal val TypographyRoleFingerprint = methods("TypographyRoleFingerprint") {
    name("toString")
    strings(", fontWeight=", ", marqueeWeight=", ", marqueeVariationSettings=")
}

// 21.45 includes an extra ROND axis on some roles. These two tuples are shared by both versions.
private val marqueeRoleAxes = arrayOf(
    "'opsz' 24, 'wdth' 25, 'wght' 600",
    "'opsz' 24, 'wdth' 100, 'wght' 400",
)

/** Native text appearance resolver: context, appearance resource ID. */
internal val NativeMarqueeTypographyFingerprint = methods("NativeMarqueeTypographyFingerprint") {
    returns(TYPEFACE)
    params(CONTEXT, "I")
    strings(*marqueeRoleAxes)
}

/** Elements typestack resolver: context, family, optional typography token, size, heavy. */
internal val ElementsMarqueeTypographyFingerprint = methods("ElementsMarqueeTypographyFingerprint") {
    returns(TYPEFACE)
    paramCount(5)
    custom {
        parameterTypes[0] == CONTEXT && parameterTypes[1] == "I" && parameterTypes[2].startsWith("L") &&
            parameterTypes[3] == "I" && parameterTypes[4] == "Z"
    }
    strings(*marqueeRoleAxes)
}

/** Elements font provider used by individual formatted-text runs, without a typography token. */
internal val ElementsMarqueeFontProviderFingerprint = methods("ElementsMarqueeFontProviderFingerprint") {
    returns(TYPEFACE)
    params(CONTEXT, STRING, "I", "Z", STRING)
    strings("YouTubeMarquee")
    calls { name("startsWith") }
    custom { !AccessFlags.STATIC.isSet(info.accessFlags) }
}

/** ResourcesCompat font resource loader: context, resource id, value, style, callback, flags. */
internal val FontResourceLoaderFingerprint = method("FontResourceLoaderFingerprint") {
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

/** Typeface of the YouTube Sans and Roboto font enum: context, style. */
internal val FontEnumTypefaceFingerprint = method("FontEnumTypefaceFingerprint") {
    inClass(fontEnum)
    exactFlags(AccessFlags.PUBLIC or AccessFlags.FINAL)
    returns(TYPEFACE)
    params(CONTEXT, "I")
}
