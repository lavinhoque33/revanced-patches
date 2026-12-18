/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0.
 * Written by lavin33, 2026-12-04
 *
 * See the included NOTICE file for GPLv3 §7(b) and §7(c) terms that apply to this code.
 */

package app.morphe.extension.music.patches.scrobbling;

import android.app.Activity;
import android.app.Dialog;
import android.content.res.ColorStateList;
import android.util.Pair;
import android.view.ViewGroup;
import android.widget.CheckBox;
import android.widget.LinearLayout;

import app.morphe.extension.music.settings.MusicSettingsStrings;
import app.morphe.extension.music.settings.ScrobblingSettings;
import app.morphe.extension.shared.settings.LegacySettingsImport;
import app.morphe.extension.shared.settings.SettingValues;
import app.morphe.extension.shared.ui.CustomDialog;
import app.morphe.extension.shared.utils.BaseThemeUtils;
import app.reseam.runtime.Export;
import app.reseam.runtime.ReseamBundle;
import app.reseam.runtime.SettingsTransferKt;

/**
 * Settings exports leave the Last.fm and ListenBrainz logins out. When one is saved, a prompt before the export
 * offers an unticked box to write them into the file, with a warning that the file then holds login tokens.
 * Without a saved login the export starts without a prompt.
 */
@SuppressWarnings("unused")
public final class ScrobblingExportOptIn {

    /** Starts the Reseam export to a file, or as text. */
    interface Exporter {
        void export(Activity activity, ReseamBundle bundle, boolean asText);
    }

    // Set while the export the user confirmed runs again, so the hook lets it through once.
    private static boolean confirmed;

    static Exporter exporter = ScrobblingExportOptIn::runtimeExport;

    private ScrobblingExportOptIn() {
    }

    /**
     * Runs before an export to a file or as text.
     *
     * @return true when the prompt is shown and the export waits for the user's choice
     */
    @Export
    public static boolean holdExport(Activity activity, ReseamBundle bundle, boolean asText) {
        if (confirmed) {
            confirmed = false;
            return false;
        }

        // A new export starts without logins, whatever an earlier one left behind.
        LegacySettingsImport.setIncludeScrobblingLogins(false);
        if (!bundle.name.equals(SettingValues.bundle()) || !hasSavedLogin()) return false;

        MusicSettingsStrings strings = MusicSettingsStrings.INSTANCE;
        CheckBox include = new CheckBox(activity);
        Runnable export = () -> {
            LegacySettingsImport.setIncludeScrobblingLogins(include.isChecked());
            continueExport(activity, bundle, asText);
        };
        Pair<Dialog, LinearLayout> prompt = CustomDialog.create(activity, strings.getScrobblingExportLoginsTitle(),
                strings.getScrobblingExportLoginsWarning(), null, strings.getScrobblingExportLoginsExport(),
                export, () -> {}, null, null, true);
        styleCheckBox(include, strings.getScrobblingExportLoginsInclude());
        // The box goes between the warning and the buttons, the last child.
        prompt.second.addView(include, prompt.second.getChildCount() - 1,
                new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT));
        prompt.first.show();
        return true;
    }

    static boolean hasSavedLogin() {
        return !ScrobblingSettings.listenbrainzToken.getValue().isBlank()
                || !ScrobblingSettings.lastfmSessionKey.getValue().isBlank()
                || !ScrobblingSettings.lastfmUsername.getValue().isBlank();
    }

    private static void styleCheckBox(CheckBox box, String text) {
        int foreground = BaseThemeUtils.getAppForegroundColor();
        int[][] states = {{android.R.attr.state_checked}, {}};
        int dimmed = (foreground & 0x00FFFFFF) | (0x66 << 24);

        box.setText(text);
        box.setChecked(false);
        box.setTextColor(foreground);
        box.setButtonTintList(new ColorStateList(states, new int[]{foreground, dimmed}));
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
