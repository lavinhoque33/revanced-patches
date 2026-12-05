/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0 or later.
 * Modified by lavinhoque33, 2026-12-04.
 * Written by lavinhoque33, 2026-11-20.
 */
package app.morphe.extension.youtube.patches.player;

import app.morphe.extension.shared.settings.SettingValues;
import app.morphe.extension.youtube.settings.PlayerSettings;
import app.reseam.runtime.Export;

public final class DoubleTapSeekPatch {
    private static final int FORWARD = 1;
    private static final int BACKWARD = 2;
    // Keep even the largest custom step representable as a signed millisecond offset.
    private static final int MAX_SEEK_SECONDS = Integer.MAX_VALUE / 1_000;

    private DoubleTapSeekPatch() {
    }

    /** Injection point: signed seconds, or zero to keep the original YouTube duration object. */
    @Export
    public static long getOverrideSeconds(int direction) {
        return switch (direction) {
            case FORWARD -> signedOverrideSeconds(true, SettingValues.intValue(PlayerSettings.doubleTapSeekForward));
            case BACKWARD -> signedOverrideSeconds(false, SettingValues.intValue(PlayerSettings.doubleTapSeekBackward));
            default -> 0;
        };
    }

    private static int signedOverrideSeconds(boolean forward, int seconds) {
        if (seconds <= 0 || seconds > MAX_SEEK_SECONDS) {
            return 0;
        }

        return forward ? seconds : -seconds;
    }
}
