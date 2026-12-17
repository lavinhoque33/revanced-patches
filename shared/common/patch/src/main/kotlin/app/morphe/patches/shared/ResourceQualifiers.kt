/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0.
 * Written by lavinhoque33, 2026-12-05.
 * Modified by lavin33, 2026-12-04
 */

package app.morphe.patches.shared

import app.reseam.patch.PatchRuntime

/**
 * Whether the engine can write [color] variants under [qualifiers]. The query parses the qualifiers
 * without changing the table. Reseam 1.6.0 has no MCC/MNC writer, which the synthetic theme
 * configurations need.
 */
fun PatchRuntime.supportsColorQualifiers(color: String, qualifiers: String): Boolean = try {
    resources.exists("color", color, qualifiers)
    true
} catch (failure: Exception) {
    if (failure.message?.contains("unsupported or out-of-order qualifier") != true) throw failure
    false
}

/**
 * Whether the precompiled Android 8–10 theme palettes can be written under [qualifiers]. When the
 * engine can't write them, the patch skips them with a warning instead of failing, and Android 8–10
 * keep the colors they get with the option off.
 */
fun PatchRuntime.canPrecompileLegacyThemes(probeColor: String, qualifiers: String): Boolean =
    supportsColorQualifiers(probeColor, qualifiers).also { supported ->
        if (!supported) {
            log.warn(
                "Precompiled legacy themes need $qualifiers resources, which this Reseam engine can't write; " +
                    "skipping them. Android 8–10 keep the colors they get with the option off.",
            )
        }
    }
