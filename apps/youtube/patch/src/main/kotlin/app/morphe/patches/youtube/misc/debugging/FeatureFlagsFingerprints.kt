/*
 * Copyright 2026 Morphe.
 * Copyright (C) 2026 lavinhoque33
 * Modified by lavinhoque33, 2026-11-14.
 * Modified by lavinhoque33, 2026-12-04.
 * https://github.com/MorpheApp/morphe-patches
 *
 * Original hard forked code:
 * https://github.com/ReVanced/revanced-patches/commit/724e6d61b2ecd868c1a9a37d465a688e83a74799
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to Morphe contributions.
 */

package app.morphe.patches.youtube.misc.debugging

import app.morphe.patches.shared.exactFlags
import app.morphe.patches.shared.returnsLike
import app.morphe.patches.shared.typeMatches
import app.morphe.patches.youtube.utils.playservice.is_21_35_or_greater
import app.reseam.patch.MethodQuery
import app.reseam.patch.classTarget
import app.reseam.patch.dex.AccessFlags
import app.reseam.patch.method

private fun hasFlags(accessFlags: Int, mask: Int) = accessFlags and mask == mask

/** Morphe's `parametersMatch` of any of the lists, with partial declarations such as `"L"` compared per position. */
private fun MethodQuery.paramsOneOf(vararg alternatives: List<String>) = custom {
    alternatives.any { declared ->
        parameterTypes.size == declared.size && parameterTypes.zip(declared).all { (actual, type) ->
            typeMatches(actual, type)
        }
    }
}

private fun MethodQuery.isPublic() = custom { hasFlags(info.accessFlags.toInt(), AccessFlags.PUBLIC) }

/** A public method, or a private static one, as the double and string accessors are declared. */
private fun MethodQuery.isPublicOrPrivateStatic() = custom {
    val flags = info.accessFlags.toInt()
    hasFlags(flags, AccessFlags.PUBLIC) || hasFlags(flags, AccessFlags.PRIVATE or AccessFlags.STATIC)
}

private const val STRING = "Ljava/lang/String;"

internal val ExperimentFlagUtilFingerprint = method("ExperimentFlagUtilFingerprint") {
    returnsLike("L")
    strings("Unable to parse proto typed experiment flag: ")
    isPublic()
    paramsOneOf(
        listOf("L", "J", "[B"),
        listOf("L", "J"),
        listOf("J", "[B"), // 21.35+
        listOf("I", "J", "[B"), // 21.41+ indexed store.
    )
    firstInAppOrder()
}

private fun MethodQuery.inExperimentFlagUtilClass() =
    inClass(classTarget("ExperimentFlagUtilFingerprint class") { ExperimentFlagUtilFingerprint.method.classDef })

internal val ExperimentalBooleanFeatureFlagFingerprint = method("ExperimentalBooleanFeatureFlagFingerprint") {
    inExperimentFlagUtilClass()
    returns("Z")
    isPublic()
    paramsOneOf(
        listOf("L", "J", "Z"),
        listOf("J", "Z"), // 21.35+
    )
    firstInAppOrder()
}

internal val ExperimentalIndexedBooleanFeatureFlagFingerprint =
    method("ExperimentalIndexedBooleanFeatureFlagFingerprint") {
        inExperimentFlagUtilClass()
        exactFlags(AccessFlags.PUBLIC or AccessFlags.FINAL)
        returns("Z")
        params("I", "J", "Z")
        firstInAppOrder()
    }

internal val ExperimentalDoubleFeatureFlagFingerprint = method("ExperimentalDoubleFeatureFlagFingerprint") {
    inExperimentFlagUtilClass()
    returns("D")
    isPublicOrPrivateStatic()
    paramsOneOf(
        listOf("L", "J", "D"),
        *if (is_21_35_or_greater) arrayOf(listOf("J", "D")) else emptyArray(),
        listOf("I", "J", "D"),
    )
    firstInAppOrder()
}

internal val ExperimentalLongFeatureFlagFingerprint = method("ExperimentalLongFeatureFlagFingerprint") {
    inExperimentFlagUtilClass()
    returns("J")
    isPublic()
    paramsOneOf(
        listOf("L", "J", "J"),
        listOf("J", "J"), // 21.35+
        listOf("I", "J", "J"),
    )
    firstInAppOrder()
}

internal val ExperimentalStringFeatureFlagFingerprint = method("ExperimentalStringFeatureFlagFingerprint") {
    inExperimentFlagUtilClass()
    returns(STRING)
    isPublicOrPrivateStatic()
    paramsOneOf(
        listOf("L", "J", STRING),
        *if (is_21_35_or_greater) arrayOf(listOf("J", STRING)) else emptyArray(),
        listOf("I", "J", STRING),
    )
    firstInAppOrder()
}

private fun MethodQuery.isHotFeatureFlagAccessor() {
    isPublic()
    paramsOneOf(listOf("J"), listOf("I", "J"))
}

/**
 * Hot config accessors without a default value parameter. YouTube 21.35+.
 * Older versions read hot flags with the same static methods as the other accessors.
 */
internal val ExperimentalHotBooleanFeatureFlagFingerprint = method("ExperimentalHotBooleanFeatureFlagFingerprint") {
    inExperimentFlagUtilClass()
    returns("Z")
    isHotFeatureFlagAccessor()
    firstInAppOrder()
}

internal val ExperimentalHotDoubleFeatureFlagFingerprint = method("ExperimentalHotDoubleFeatureFlagFingerprint") {
    inExperimentFlagUtilClass()
    returns("D")
    isHotFeatureFlagAccessor()
    firstInAppOrder()
}

internal val ExperimentalHotLongFeatureFlagFingerprint = method("ExperimentalHotLongFeatureFlagFingerprint") {
    inExperimentFlagUtilClass()
    returns("J")
    isHotFeatureFlagAccessor()
    firstInAppOrder()
}

internal val ExperimentalHotStringFeatureFlagFingerprint = method("ExperimentalHotStringFeatureFlagFingerprint") {
    inExperimentFlagUtilClass()
    returns(STRING)
    isHotFeatureFlagAccessor()
    firstInAppOrder()
}

/**
 * Bootstrap store. Bit packed flags saved to disk and read on startup,
 * before the server config is loaded. Server flags are copied to it when a config is applied.
 */
internal val BootstrapStoreSerializeFingerprint = method("BootstrapStoreSerializeFingerprint") {
    strings("!serialize")
    firstInAppOrder()
}

/**
 * All bootstrap store reads use this method. The parameter is the packed flag id.
 */
internal val BootstrapStoreReadFingerprint = method("BootstrapStoreReadFingerprint") {
    inClass(classTarget("BootstrapStoreSerializeFingerprint class") {
        BootstrapStoreSerializeFingerprint.method.classDef
    })
    exactFlags(AccessFlags.PUBLIC or AccessFlags.FINAL)
    returns("J")
    params("I")
    firstInAppOrder()
}
