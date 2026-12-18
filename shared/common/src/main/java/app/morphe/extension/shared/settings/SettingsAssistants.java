/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0.
 * Modified by lavin33, 2026-12-04
 */

package app.morphe.extension.shared.settings;

import androidx.annotation.Nullable;

import app.reseam.runtime.Export;

/**
 * Holds the optional settings assistant. Without the assistant patch {@link #attach()} does nothing and search
 * stays ordinary word search; the patch replaces its body with a call that links the assistant extension.
 */
public final class SettingsAssistants {
    @Nullable
    private static volatile SettingsAssistantBridge installed;

    private SettingsAssistants() {
    }

    /** Replaced by the assistant patch; called each time a settings page gets its search bar. */
    @Export
    public static void attach() {
    }

    /** Called by the assistant extension from its {@code attach}. */
    public static void install(SettingsAssistantBridge bridge) {
        installed = bridge;
    }

    @Nullable
    public static SettingsAssistantBridge installed() {
        return installed;
    }
}
