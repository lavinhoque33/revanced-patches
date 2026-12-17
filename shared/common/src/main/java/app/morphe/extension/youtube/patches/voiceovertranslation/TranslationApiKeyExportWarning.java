/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0.
 * Written by lavin33, 2026-12-04
 *
 * See the included NOTICE file for GPLv3 §7(b) and §7(c) terms that apply to this code.
 */

package app.morphe.extension.youtube.patches.voiceovertranslation;

import android.app.Activity;

import app.morphe.extension.shared.settings.SettingValues;
import app.morphe.extension.shared.ui.CustomDialog;
import app.morphe.extension.youtube.settings.VoiceOverTranslationGoogleSettings;
import app.morphe.extension.youtube.settings.YouTubeSettingsStrings;
import app.reseam.runtime.Export;
import app.reseam.runtime.ReseamBundle;
import app.reseam.runtime.SettingsTransferKt;

/**
 * Settings exports keep the OpenRouter and custom provider API keys, as in Morphe, and warn about them with
 * Morphe's message and its "Do not show again" choice. Morphe shows the warning after the file is written; here it
 * comes before the export starts, so the user can still cancel it.
 */
@SuppressWarnings("unused")
public final class TranslationApiKeyExportWarning {

    /** Starts the Reseam export to a file, or as text. */
    interface Exporter {
        void export(Activity activity, ReseamBundle bundle, boolean asText);
    }

    // Set while the export the user confirmed runs again, so the hook lets it through once.
    private static boolean confirmed;

    static Exporter exporter = TranslationApiKeyExportWarning::runtimeExport;

    private TranslationApiKeyExportWarning() {
    }

    /**
     * Runs before an export to a file or as text.
     *
     * @return true when the warning is shown and the export waits for the user's choice
     */
    @Export
    public static boolean holdExport(Activity activity, ReseamBundle bundle, boolean asText) {
        if (confirmed) {
            confirmed = false;
            return false;
        }
        if (!bundle.name.equals(SettingValues.bundle()) || !warningNeeded()) return false;

        Runnable export = () -> continueExport(activity, bundle, asText);
        Runnable exportAndHide = () -> {
            VoiceOverTranslationGoogleSettings.googleVotHideExportWarning.setValue(true);
            export.run();
        };
        CustomDialog.create(activity, null,
                YouTubeSettingsStrings.INSTANCE.getMorpheVotExportApiKeyWarning(), null, null, export, () -> {},
                YouTubeSettingsStrings.INSTANCE.getRevancedSbSettingsRevancedExportUserIdWarningDismiss(),
                exportAndHide, true).first.show();
        return true;
    }

    static boolean warningNeeded() {
        if (VoiceOverTranslationGoogleSettings.googleVotHideExportWarning.getValue()) return false;

        return !VoiceOverTranslationGoogleSettings.googleVotOpenrouterApiKey.getValue().trim().isEmpty()
                || !VoiceOverTranslationGoogleSettings.googleVotCustomApiKey.getValue().trim().isEmpty();
    }

    private static void continueExport(Activity activity, ReseamBundle bundle, boolean asText) {
        confirmed = true;
        exporter.export(activity, bundle, asText);
    }

    private static void runtimeExport(Activity activity, ReseamBundle bundle, boolean asText) {
        if (asText) {
            SettingsTransferKt.settingsAsText(activity, bundle);
        } else {
            SettingsTransferKt.exportSettings(activity, bundle);
        }
    }
}
