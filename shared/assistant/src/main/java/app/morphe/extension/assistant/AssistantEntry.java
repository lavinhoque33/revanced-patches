/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0.
 * Modified by lavin33, 2026-12-04
 */

package app.morphe.extension.assistant;

import static app.morphe.extension.assistant.AssistantText.str;

import android.app.Activity;

import app.morphe.extension.shared.settings.SettingsAssistants;
import app.morphe.extension.shared.utils.Utils;
import app.reseam.runtime.Export;

/**
 * The entry points the assistant patch links into the settings. This extension is a DEX of its own and is only
 * linked when the patch applies, so ordinary settings search never loads it.
 */
public final class AssistantEntry {
    private static boolean attached;

    private AssistantEntry() {
    }

    /** Installs the assistant behind the settings search; safe to call for every search bar. */
    @Export
    public static void attach() {
        if (attached || !AiSearchAvailability.isSupported()) {
            return;
        }
        attached = true;
        SettingsAssistant.watchType();
        SettingsAssistants.install(AssistantBridge.get());
    }

    /** The "Manage model" action: status, download with consent, and removal. */
    @Export
    public static void manageModel(Activity activity) {
        SettingsAssistant.showModelOptions(activity);
    }

    /** Called after the user picked a type; a type this device cannot run goes back to word search. */
    @Export
    public static void onTypeChanged(Activity activity) {
        AiSearchType selected = SettingsAssistant.getActiveType();
        boolean unavailable = selected != AiSearchType.NONE && !(selected == AiSearchType.GEMINI_NANO
                ? AiSearchAvailability.isGeminiNanoEligible() : AiSearchAvailability.getSupportedAbi() != null);
        if (unavailable) {
            AssistantPrefs.setType(AiSearchType.NONE);
            Utils.showToastShort(str("settings_ai_search_summary_unavailable"));
        }
        SettingsAssistant.applyTypeChange();
    }

    /** The summary of the type row, which says what the selection does or that this device cannot do it. */
    @Export
    public static String typeSummary() {
        if (!AiSearchAvailability.isSupported()) {
            return str("settings_ai_search_summary_unavailable");
        }
        return switch (SettingsAssistant.getActiveType()) {
            case NONE -> str("settings_ai_search_type_summary");
            case GEMINI_NANO -> str("settings_ai_search_summary_gemini_nano");
            case GEMMA_EMBEDDINGS -> str("settings_ai_search_summary_embedding_gemma");
        };
    }
}
