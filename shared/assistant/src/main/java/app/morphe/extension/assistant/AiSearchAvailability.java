/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches/pull/5927
 *
 * Licensed under the GNU General Public License v3.0.
 * Modified by lavin33, 2026-12-04
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to this code.
 */

package app.morphe.extension.assistant;

import android.os.Build;
import android.os.Process;

import androidx.annotation.Nullable;

/** Checks process compatibility without contacting AICore or starting a model download. */
final class AiSearchAvailability {
    private AiSearchAvailability() {
    }

    /** The device ABI for the downloadable LiteRT libraries, if usable in this process. */
    @Nullable
    static String getSupportedAbi() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O || !Process.is64Bit()) {
            return null;
        }

        for (String abi : Build.SUPPORTED_64_BIT_ABIS) {
            if ("arm64-v8a".equals(abi) || "x86_64".equals(abi)) {
                return abi;
            }
        }
        return null;
    }

    /** AICore determines actual model support after this basic platform check. */
    static boolean isGeminiNanoEligible() {
        return Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE && Process.is64Bit();
    }

    static boolean isSupported() {
        return isGeminiNanoEligible() || getSupportedAbi() != null;
    }
}
