/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to Morphe contributions.
 *
 * Modified by lavin33, 2026-12-04.
 */

package app.morphe.patches.youtube.utils.litho.rendernext

import app.morphe.patches.shared.ANYWHERE
import app.reseam.patch.MethodTarget
import app.reseam.patch.dex.AccessFlags
import app.reseam.patch.dex.Opcode
import app.reseam.patch.dex.methodRef
import app.reseam.patch.dex.opcode
import app.reseam.patch.dex.typeRef
import app.reseam.patch.method
import app.reseam.patch.methods
import app.reseam.patch.point
import app.reseam.patch.points
import app.reseam.patch.types.FieldRef
import app.reseam.patch.types.MethodRef

internal const val RenderNextFlagLiteral = 45661418L

/**
 * Getter of the RenderNext flag.
 * Until 21.29 it's also used to provide ElementsServices to the present context of the section list,
 * 21.30+ it's used only to convert Litho components to RenderNext.
 */
internal val RenderNextFeatureFlagFingerprint = methods("RenderNextFeatureFlagFingerprint") {
    returns("Z")
    params()
    literals(RenderNextFlagLiteral)
}

/**
 * Provides ElementsServices to the section list, if the RenderNext flag is enabled.
 * 21.30 - 21.48 the flag is inlined here instead of using [RenderNextFeatureFlagFingerprint].
 */
internal val RenderNextPresentContextFeatureFlagFingerprint = methods("RenderNextPresentContextFeatureFlagFingerprint") {
    literals(RenderNextFlagLiteral)
    opcode(Opcode.CHECK_CAST)
    custom {
        instructions.any {
            it.opcode == Opcode.CHECK_CAST &&
                    it.typeRef == "Lcom/google/android/libraries/multiplatform/elements/ElementsServices;"
        }
    }
}

/**
 * Reads the enable_rendernext field of an Element proto, set by the server.
 * If true, the element is presented with an ElementsView instead of Litho.
 */
internal val RenderNextEnablementCheckFingerprint = method("RenderNextEnablementCheckFingerprint") {
    returns("Z")
    strings("Failed to read Element proto passed in to RenderNextEnablementCheck: ")
}

/**
 * The calls of the enablement check, if it reads the bytes of the element, such as in 20.51 and 21.45.
 */
internal fun renderNextEnablementChecks(enablementCheck: MethodRef) = methods("renderNextEnablementChecks") {
    calls(enablementCheck)
}.points { where { methodRef == enablementCheck } }

/**
 * The proto readers the callers of the enablement check create from the bytes of the element and its length,
 * if the check reads a proto reader.
 */
internal fun renderNextEnablementCheckReaders(enablementCheck: MethodRef) =
    methods("renderNextEnablementCheckReaders") {
        calls(enablementCheck)
    }.points {
        opcode(Opcode.ARRAY_LENGTH)
        then(within = 2) { invoke(Opcode.INVOKE_STATIC) { params("[B", "I", "I", "Z") } }
        then { opcode(Opcode.MOVE_RESULT_OBJECT) }
        then { where { methodRef == enablementCheck } }
    }.all.map { it.previous { opcode(Opcode.MOVE_RESULT_OBJECT) }.previous { opcode(Opcode.INVOKE_STATIC) } }

/**
 * Callers of the enablement check, that decide if an element is RenderNext.
 * The first boolean they read is the RenderNext field of the element config, set by the server.
 */
internal fun getRenderNextConfigFieldFingerprint(enablementCheck: MethodRef) = methods("getRenderNextConfigFieldFingerprint") {
    calls(enablementCheck)
    accesses { type("Z") }
    opcode(Opcode.IGET_BOOLEAN)
}

internal fun getRenderNextConfigFieldFingerprintMatch0(fingerprint: MethodTarget) = fingerprint.point {
    opcode(Opcode.IGET_BOOLEAN)
    field { type("Z") }
}

/**
 * Reads the RenderNext field of the element config.
 */
private fun getRenderNextConfigFieldReadFingerprint(configField: FieldRef) = methods("getRenderNextConfigFieldReadFingerprint") {
    accesses { owner(configField.definingClass); name(configField.name); type(configField.fieldType) }
    opcode(Opcode.IGET_BOOLEAN)
}

internal fun getRenderNextConfigFieldReadFingerprintMatch0(configField: FieldRef) =
    getRenderNextConfigFieldReadFingerprint(configField).points {
        opcode(Opcode.IGET_BOOLEAN)
        field { owner(configField.definingClass); name(configField.name); type(configField.fieldType) }
    }

/**
 * Checks if a component identifier is in the comma separated list of the flag 45661551
 * ("template" or "parentTemplate:template"). If true, the Litho component is converted to RenderNext.
 * 20.29 - 21.48.
 */
internal val RenderNextTemplateCheckFingerprint = method("RenderNextTemplateCheckFingerprint") {
    flags(AccessFlags.STATIC)
    returns("Z")
    paramCount(3)
    param(1, "Ljava/lang/String;")
    param(2, "Ljava/lang/String;")
    literals(58)
    calls { owner("Ljava/lang/String;"); name("indexOf"); params("I"); returns("I") }
    calls { owner("Ljava/lang/String;"); name("substring"); params("I", "I"); returns("Ljava/lang/String;") }
    custom {
        info.accessFlags.toInt() == AccessFlags.STATIC &&
                parameterTypes[0].startsWith("L")
    }
}

/**
 * Opens the Home browse with the page fragment if the client flag 1073830434 is enabled, on phones.
 * The page fragment renders the whole page with RenderNext (ElementsPageHost) when the server sends
 * the page as an element instead of a section list.
 */
internal val PageFragmentRouteFingerprint = method("PageFragmentRouteFingerprint") {
    flags(AccessFlags.PUBLIC or AccessFlags.FINAL)
    paramCount(4)
    param(1, "Z")
    param(2, "Z")
    param(3, "Z")
    strings("top_level_browse_pane")
    literals(1073830434L)
    calls { params("I"); returns("Z") }
    opcode(Opcode.MOVE_RESULT)
    custom {
        info.accessFlags.toInt() == (AccessFlags.PUBLIC or AccessFlags.FINAL) &&
                returnType.startsWith("L") &&
                parameterTypes[0].startsWith("L")
    }
}

internal const val ElementsRuntimeMetadataFlagLiteral = 45864244L

/**
 * Gets the Elements runtime metadata that is sent with every InnerTube request,
 * if the client flag 45864244 (enableRuntimeMetadataTracking) is enabled.
 * 21.46+.
 */
internal val ElementsRuntimeMetadataFingerprint = method("ElementsRuntimeMetadataFingerprint") {
    returns("Lcom/google/protos/youtube/api/innertube/ElementsRuntimeMetadataOuterClass\$ElementsRuntimeMetadata;")
    params()
    literals(ElementsRuntimeMetadataFlagLiteral)
    strings("Failed to read Elements runtime metadata")
}

internal val PageFragmentRouteFingerprintMatch1 = PageFragmentRouteFingerprint.point {
    string("top_level_browse_pane")
    then(within = ANYWHERE) { literal(1073830434L) }
    then(within = 5) { invoke(Opcode.INVOKE_INTERFACE) { params("I"); returns("Z") } }
    then { opcode(Opcode.MOVE_RESULT) }
}.previous { literal(1073830434L) }
