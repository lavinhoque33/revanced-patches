/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0.
 * Modified by lavin33, 2026-12-04
 */

package app.morphe.extension.assistant;

import app.reseam.runtime.Reseam;
import app.reseam.runtime.Settings;

/** The stored settings of the assistant, which live in the RVX settings bundle. */
final class AssistantPrefs {
    static final String BUNDLE = "rvx-lavin";
    static final String TYPE_KEY = "morphe_settings_ai_search_type";
    private static final String GUIDE_DISMISSED_KEY = "morphe_settings_ai_search_guide_dismissed";
    private static final String LOCAL_MODEL_KEY = "morphe_settings_assistant_local_model";

    private AssistantPrefs() {
    }

    static Settings settings() {
        return Reseam.bundle(BUNDLE).getSettings();
    }

    /** The selected backend; word search when the stored value is not one of the known ones. */
    static AiSearchType getType() {
        try {
            return AiSearchType.valueOf(settings().getChoice(TYPE_KEY, AiSearchType.NONE.name()));
        } catch (IllegalArgumentException ex) {
            return AiSearchType.NONE;
        }
    }

    static void setType(AiSearchType type) {
        settings().setString(TYPE_KEY, type.name());
    }

    static boolean isGuideDismissed() {
        return settings().getBoolean(GUIDE_DISMISSED_KEY, false);
    }

    static void setGuideDismissed(boolean dismissed) {
        settings().setBoolean(GUIDE_DISMISSED_KEY, dismissed);
    }

    static String getInstalledModel() {
        return settings().getString(LOCAL_MODEL_KEY, "");
    }

    static void setInstalledModel(String id) {
        settings().setString(LOCAL_MODEL_KEY, id);
    }
}
