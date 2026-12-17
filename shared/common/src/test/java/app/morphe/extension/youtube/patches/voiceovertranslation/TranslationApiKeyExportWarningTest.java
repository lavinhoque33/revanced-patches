/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0.
 * Written by lavin33, 2026-12-04
 *
 * See the included NOTICE file for GPLv3 §7(b) and §7(c) terms that apply to this code.
 */

package app.morphe.extension.youtube.patches.voiceovertranslation;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.app.Dialog;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import org.json.JSONObject;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.util.ReflectionHelpers;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowDialog;
import org.robolectric.shadows.ShadowLooper;

import app.morphe.extension.shared.settings.LegacySettingsImport;
import app.morphe.extension.shared.settings.SettingValues;
import app.morphe.extension.youtube.settings.VoiceOverTranslationGoogleSettings;
import app.morphe.extension.youtube.settings.YouTubeSettingsStrings;
import app.morphe.extension.youtube.testing.YouTubeTestApp;
import app.reseam.runtime.Reseam;
import app.reseam.runtime.ReseamBundle;

import java.util.ArrayList;
import java.util.List;

/** Exports keep the translation API keys and warn about them first, as Morphe warns after its export. */
@RunWith(RobolectricTestRunner.class)
@Config(manifest = Config.NONE, sdk = 28)
public class TranslationApiKeyExportWarningTest {
    private static final YouTubeSettingsStrings STRINGS = YouTubeSettingsStrings.INSTANCE;

    private ActivityController<Activity> controller;
    private Activity activity;
    private ReseamBundle bundle;
    private final List<String> exports = new ArrayList<>();

    @Before
    public void setUp() throws Exception {
        YouTubeTestApp.install();
        ShadowDialog.reset();
        controller = Robolectric.buildActivity(Activity.class).setup();
        activity = controller.get();
        bundle = Reseam.bundle(SettingValues.bundle());
        ReflectionHelpers.setStaticField(TranslationApiKeyExportWarning.class, "confirmed", false);
        TranslationApiKeyExportWarning.exporter = (exportActivity, exportBundle, asText) -> {
            assertEquals(activity, exportActivity);
            exports.add(asText ? "text" : "file");
            // The real export runs through the hooked method again.
            assertFalse(TranslationApiKeyExportWarning.holdExport(exportActivity, exportBundle, asText));
        };
        VoiceOverTranslationGoogleSettings.googleVotHideExportWarning.setValue(false);
        VoiceOverTranslationGoogleSettings.googleVotOpenrouterApiKey.setValue("");
        VoiceOverTranslationGoogleSettings.googleVotCustomApiKey.setValue("");
    }

    @After
    public void tearDown() {
        VoiceOverTranslationGoogleSettings.googleVotHideExportWarning.setValue(false);
        VoiceOverTranslationGoogleSettings.googleVotOpenrouterApiKey.setValue("");
        VoiceOverTranslationGoogleSettings.googleVotCustomApiKey.setValue("");
        controller.close();
        TranslationApiKeyExportWarning.exporter = (exportActivity, exportBundle, asText) -> {
        };
        YouTubeTestApp.uninstall();
    }

    @Test
    public void apiKeysStayInExportedSettings() throws Exception {
        String customKey = VoiceOverTranslationGoogleSettings.googleVotCustomApiKey.getKey();
        String openRouterKey = VoiceOverTranslationGoogleSettings.googleVotOpenrouterApiKey.getKey();
        JSONObject file = new JSONObject().put("settings", new JSONObject()
                .put(customKey, "sk-custom")
                .put(openRouterKey, "sk-or-key"));

        LegacySettingsImport.removeExportSecrets(file, bundle);

        JSONObject exported = file.getJSONObject("settings");
        assertEquals("sk-custom", exported.getString(customKey));
        assertEquals("sk-or-key", exported.getString(openRouterKey));
    }

    @Test
    public void exportWithoutAnApiKeyIsNotHeld() {
        assertFalse(TranslationApiKeyExportWarning.holdExport(activity, bundle, false));
        assertNull(ShadowDialog.getLatestDialog());
    }

    @Test
    public void eitherKeyShowsTheWarningUntilItIsHidden() {
        VoiceOverTranslationGoogleSettings.googleVotOpenrouterApiKey.setValue("sk-or-key");
        assertTrue(TranslationApiKeyExportWarning.warningNeeded());

        VoiceOverTranslationGoogleSettings.googleVotOpenrouterApiKey.setValue("");
        VoiceOverTranslationGoogleSettings.googleVotCustomApiKey.setValue("sk-custom");
        assertTrue(TranslationApiKeyExportWarning.warningNeeded());

        VoiceOverTranslationGoogleSettings.googleVotHideExportWarning.setValue(true);
        assertFalse(TranslationApiKeyExportWarning.warningNeeded());
    }

    @Test
    public void confirmingTheWarningExportsToAFileOnce() {
        VoiceOverTranslationGoogleSettings.googleVotCustomApiKey.setValue("sk-custom");

        assertTrue(TranslationApiKeyExportWarning.holdExport(activity, bundle, false));
        Dialog dialog = ShadowDialog.getLatestDialog();
        assertNotNull(dialog);
        assertNotNull(findText(dialog.getWindow().getDecorView(), STRINGS.getMorpheVotExportApiKeyWarning()));
        assertTrue(exports.isEmpty());

        click(dialog, activity.getString(android.R.string.ok));

        assertEquals(List.of("file"), exports);
        assertFalse(VoiceOverTranslationGoogleSettings.googleVotHideExportWarning.getValue());
        // The next export asks again.
        assertTrue(TranslationApiKeyExportWarning.holdExport(activity, bundle, false));
    }

    @Test
    public void doNotShowAgainExportsAndHidesTheWarning() {
        VoiceOverTranslationGoogleSettings.googleVotOpenrouterApiKey.setValue("sk-or-key");

        assertTrue(TranslationApiKeyExportWarning.holdExport(activity, bundle, true));
        click(ShadowDialog.getLatestDialog(), STRINGS.getRevancedSbSettingsRevancedExportUserIdWarningDismiss());

        assertEquals(List.of("text"), exports);
        assertTrue(VoiceOverTranslationGoogleSettings.googleVotHideExportWarning.getValue());
        assertFalse(TranslationApiKeyExportWarning.holdExport(activity, bundle, false));
    }

    @Test
    public void cancellingTheWarningExportsNothing() {
        VoiceOverTranslationGoogleSettings.googleVotCustomApiKey.setValue("sk-custom");

        assertTrue(TranslationApiKeyExportWarning.holdExport(activity, bundle, true));
        ShadowDialog.getLatestDialog().cancel();
        ShadowLooper.idleMainLooper();

        assertTrue(exports.isEmpty());
        assertTrue(TranslationApiKeyExportWarning.holdExport(activity, bundle, true));
    }

    private static void click(Dialog dialog, String text) {
        View button = findText(dialog.getWindow().getDecorView(), text);
        assertNotNull("No button " + text, button);
        button.performClick();
        ShadowLooper.idleMainLooper();
    }

    private static View findText(View view, String text) {
        if (view instanceof TextView && text.contentEquals(((TextView) view).getText())) return view;
        if (!(view instanceof ViewGroup)) return null;

        ViewGroup group = (ViewGroup) view;
        for (int i = 0; i < group.getChildCount(); i++) {
            View found = findText(group.getChildAt(i), text);
            if (found != null) return found;
        }
        return null;
    }
}
