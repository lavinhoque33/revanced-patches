/*
 * Copyright 2026 Morphe.
 * Copyright (C) 2026 lavinhoque33
 * Modified by lavinhoque33, 2026-11-14.
 * Modified by lavinhoque33, 2026-12-04.
 * https://github.com/MorpheApp/morphe-patches/pull/2638
 * https://github.com/MorpheApp/morphe-patches/pull/4416
 *
 * Original hard forked code:
 * https://github.com/ReVanced/revanced-patches/commit/724e6d61b2ecd868c1a9a37d465a688e83a74799
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to Morphe contributions.
 */

package app.morphe.patches.youtube.misc.debugging

import app.morphe.extension.shared.patches.bindings.EnableDebuggingPatch
import app.morphe.patches.youtube.utils.playservice.is_21_35_or_greater
import app.morphe.patches.youtube.utils.playservice.is_21_41_or_greater
import app.reseam.patch.MethodTarget
import app.reseam.patch.PatchRuntime
import app.reseam.patch.ValueRef
import app.reseam.patch.after

/** The accessors read the flag id from their first long parameter, which follows an optional index or config. */
private fun MethodTarget.flagParameter(): Int =
    parameterTypes.indexOf("J").also { check(it >= 0) { "Method has no long parameter: $descriptor" } }

private fun MethodTarget.overrideBooleanFeatureValue() {
    val flag = flagParameter()
    after { result.assign(EnableDebuggingPatch.isBooleanFeatureFlagEnabled(result, param(flag))) }
}

/** The default value parameter follows the flag, accessors without one default to zero. */
private fun MethodTarget.overrideDoubleFeatureValue(hasDefaultParameter: Boolean = true) {
    val flag = flagParameter()
    after {
        val default = if (hasDefaultParameter) param(flag + 1) else double(0.0)
        result.assign(EnableDebuggingPatch.isDoubleFeatureFlagEnabled(result, param(flag), default))
    }
}

private fun MethodTarget.overrideLongFeatureValue(hasDefaultParameter: Boolean = true) {
    val flag = flagParameter()
    after {
        val default = if (hasDefaultParameter) param(flag + 1) else long(0L)
        result.assign(EnableDebuggingPatch.isLongFeatureFlagEnabled(result, param(flag), default))
    }
}

/** Accessors without a default value parameter default to an empty string. */
private fun MethodTarget.overrideStringFeatureValue(hasDefaultParameter: Boolean = true) {
    val flag = flagParameter()
    after {
        val default: ValueRef = if (hasDefaultParameter) param(flag + 1) else string("")
        result.assign(EnableDebuggingPatch.isStringFeatureFlagEnabled(result, param(flag), default))
    }
}

/** Missing accessors must not disable the existing debugging hooks. */
private fun PatchRuntime.hookFlag(name: String, target: MethodTarget, hook: MethodTarget.() -> Unit): Boolean = try {
    // Resolve before changing the method, so a missing class or method is harmless.
    val method = target.method
    target.hook()
    log.info("Feature flags: $name -> $method")
    true
} catch (exception: Exception) {
    log.warn("Feature flags: skipping $name: ${exception.message}")
    false
}

/**
 * Hooks the accessors that read feature flags.
 *
 * @return If the boolean accessor was hooked, the other accessors only add to what the manager can show.
 */
internal fun PatchRuntime.hookFeatureFlags(): Boolean {
    val booleanHooked = hookFlag("boolean", ExperimentalBooleanFeatureFlagFingerprint) {
        overrideBooleanFeatureValue()
    }
    if (is_21_41_or_greater) {
        hookFlag("indexed boolean", ExperimentalIndexedBooleanFeatureFlagFingerprint) {
            overrideBooleanFeatureValue()
        }
    }

    hookFlag("string", ExperimentalStringFeatureFlagFingerprint) { overrideStringFeatureValue() }

    if (is_21_35_or_greater) {
        hookFlag("double", ExperimentalDoubleFeatureFlagFingerprint) { overrideDoubleFeatureValue() }
        hookFlag("long", ExperimentalLongFeatureFlagFingerprint) { overrideLongFeatureValue() }
        hookFlag("hot boolean", ExperimentalHotBooleanFeatureFlagFingerprint) { overrideBooleanFeatureValue() }
        hookFlag("hot double", ExperimentalHotDoubleFeatureFlagFingerprint) {
            overrideDoubleFeatureValue(hasDefaultParameter = false)
        }
        hookFlag("hot long", ExperimentalHotLongFeatureFlagFingerprint) {
            overrideLongFeatureValue(hasDefaultParameter = false)
        }
        hookFlag("hot string", ExperimentalHotStringFeatureFlagFingerprint) {
            overrideStringFeatureValue(hasDefaultParameter = false)
        }
    }

    if (!is_21_35_or_greater) {
        // The older accessors are private static methods that reuse their parameter registers. Hooking the
        // value, flag and default (six registers) leaves the engine no room to move them, and it fails the patch.
        log.warn("Feature flags: skipping double and long flags, they are hooked on YouTube 21.35 and newer")
    }

    hookFlag("bootstrap", BootstrapStoreReadFingerprint) {
        after { result.assign(EnableDebuggingPatch.isBootstrapFeatureFlagEnabled(result, param(0))) }
    }

    return booleanHooked
}
