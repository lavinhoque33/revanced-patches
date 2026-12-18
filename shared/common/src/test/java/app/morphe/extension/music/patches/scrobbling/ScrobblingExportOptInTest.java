/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0.
 * Written by lavin33, 2026-12-04
 */
package app.morphe.extension.music.patches.scrobbling;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.robolectric.util.ReflectionHelpers.callInstanceMethod;
import static org.robolectric.util.ReflectionHelpers.callStaticMethod;
import static org.robolectric.util.ReflectionHelpers.ClassParameter.from;

import android.app.Activity;
import android.app.Dialog;
import android.content.SharedPreferences;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CheckBox;
import android.widget.TextView;

import org.json.JSONObject;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowDialog;
import org.robolectric.shadows.ShadowLooper;
import org.robolectric.util.ReflectionHelpers;

import kotlin.Unit;
import kotlin.jvm.functions.Function1;

import java.util.ArrayList;
import java.util.List;

import app.morphe.extension.music.patches.MusicTestEnv;
import app.morphe.extension.music.settings.MusicSettingsStrings;
import app.morphe.extension.music.settings.ScrobblingSettings;
import app.morphe.extension.shared.settings.BaseAppSettings;
import app.morphe.extension.shared.settings.LegacySettingsImport;
import app.morphe.extension.shared.settings.SettingValues;
import app.morphe.extension.shared.utils.Utils;
import app.reseam.runtime.Reseam;
import app.reseam.runtime.ReseamBundle;
import app.reseam.runtime.Settings;
import app.reseam.runtime.SettingsTransferKt;

/**
 * Exports keep the settings search history and leave the Last.fm and ListenBrainz logins out, unless the user ticks
 * the box in the prompt before the export. An import takes both back, from an export or from a Morphe backup.
 */
@RunWith(RobolectricTestRunner.class)
@Config(manifest = Config.NONE, sdk = 28)
public class ScrobblingExportOptInTest {
    private static final MusicSettingsStrings STRINGS = MusicSettingsStrings.INSTANCE;
    private static final String HISTORY_KEY = "revanced_settings_search_entries";
    private static final String SESSION_KEY = "morphe_music_lastfm_session_key";
    private static final String USER_NAME = "morphe_music_lastfm_username";
    private static final String TOKEN = "morphe_music_listenbrainz_token";

    private static final String HISTORY = "audio ducking\nshorts dimming";

    private ActivityController<Activity> controller;
    private Activity activity;
    private ReseamBundle bundle;
    private final List<JSONObject> files = new ArrayList<>();

    @Before
    public void setUp() throws Exception {
        var context = RuntimeEnvironment.getApplication();
        Utils.setContext(context);
        MusicTestEnv.install(context);
        ShadowDialog.reset();
        controller = Robolectric.buildActivity(Activity.class).setup();
        activity = controller.get();
        bundle = Reseam.bundle(SettingValues.bundle());
        ReflectionHelpers.setStaticField(ScrobblingExportOptIn.class, "confirmed", false);
        LegacySettingsImport.setIncludeScrobblingLogins(false);
        // What the settings export writes, with the hook the patch adds after it.
        ScrobblingExportOptIn.exporter = (exportActivity, exportBundle, asText) -> {
            assertEquals(activity, exportActivity);
            assertFalse(ScrobblingExportOptIn.holdExport(exportActivity, exportBundle, asText));
            files.add(exportFile());
        };
        clearSettings();
    }

    @After
    public void tearDown() {
        clearSettings();
        controller.close();
        ScrobblingExportOptIn.exporter = (exportActivity, exportBundle, asText) -> {
        };
    }

    @Test
    public void exportWithoutTheBoxKeepsHistoryAndLeavesLoginsOut() throws Exception {
        saveHistoryAndLogins();

        assertTrue(ScrobblingExportOptIn.holdExport(activity, bundle, false));
        assertTrue(files.isEmpty());
        click(ShadowDialog.getLatestDialog(), STRINGS.getScrobblingExportLoginsExport());

        assertEquals(1, files.size());
        JSONObject settings = files.get(0).getJSONObject("settings");
        assertEquals(HISTORY, settings.getString(HISTORY_KEY));
        assertFalse(settings.has(SESSION_KEY));
        assertFalse(settings.has(USER_NAME));
        assertFalse(settings.has(TOKEN));
    }

    @Test
    public void exportWithTheBoxWritesHistoryAndLogins() throws Exception {
        saveHistoryAndLogins();

        assertTrue(ScrobblingExportOptIn.holdExport(activity, bundle, true));
        Dialog dialog = ShadowDialog.getLatestDialog();
        assertNotNull(findText(dialog.getWindow().getDecorView(), STRINGS.getScrobblingExportLoginsWarning()));
        CheckBox box = findBox(dialog.getWindow().getDecorView());
        assertFalse("The box starts unticked", box.isChecked());
        assertEquals(STRINGS.getScrobblingExportLoginsInclude(), box.getText().toString());
        box.setChecked(true);
        click(dialog, STRINGS.getScrobblingExportLoginsExport());

        JSONObject settings = files.get(0).getJSONObject("settings");
        assertEquals(HISTORY, settings.getString(HISTORY_KEY));
        assertEquals("synthetic-session", settings.getString(SESSION_KEY));
        assertEquals("synthetic-user", settings.getString(USER_NAME));
        assertEquals("synthetic-token", settings.getString(TOKEN));
    }

    @Test
    public void theBoxAppliesToOneExportOnly() throws Exception {
        saveHistoryAndLogins();
        assertTrue(ScrobblingExportOptIn.holdExport(activity, bundle, false));
        findBox(ShadowDialog.getLatestDialog().getWindow().getDecorView()).setChecked(true);
        click(ShadowDialog.getLatestDialog(), STRINGS.getScrobblingExportLoginsExport());

        assertTrue(ScrobblingExportOptIn.holdExport(activity, bundle, false));
        click(ShadowDialog.getLatestDialog(), STRINGS.getScrobblingExportLoginsExport());

        assertTrue(files.get(0).getJSONObject("settings").has(TOKEN));
        assertFalse(files.get(1).getJSONObject("settings").has(TOKEN));
    }

    @Test
    public void exportWithoutASavedLoginIsNotHeldAndKeepsHistory() throws Exception {
        BaseAppSettings.settingsSearchEntries.setValue(HISTORY);

        assertFalse(ScrobblingExportOptIn.holdExport(activity, bundle, false));
        assertNull(ShadowDialog.getLatestDialog());
        assertEquals(HISTORY, exportFile().getJSONObject("settings").getString(HISTORY_KEY));
    }

    @Test
    public void cancellingThePromptExportsNothing() throws Exception {
        ScrobblingSettings.listenbrainzToken.setValue("synthetic-token");

        assertTrue(ScrobblingExportOptIn.holdExport(activity, bundle, false));
        findBox(ShadowDialog.getLatestDialog().getWindow().getDecorView()).setChecked(true);
        ShadowDialog.getLatestDialog().cancel();
        ShadowLooper.idleMainLooper();

        assertTrue(files.isEmpty());
        // The ticked box of the cancelled prompt does not carry over to the next export.
        assertTrue(ScrobblingExportOptIn.holdExport(activity, bundle, false));
        click(ShadowDialog.getLatestDialog(), STRINGS.getScrobblingExportLoginsExport());
        assertFalse(files.get(0).getJSONObject("settings").has(TOKEN));
    }

    @Test
    public void exportRoundTripKeepsHistoryAndLoginsOnlyWhenTheyWereExported() throws Exception {
        saveHistoryAndLogins();
        assertTrue(ScrobblingExportOptIn.holdExport(activity, bundle, false));
        findBox(ShadowDialog.getLatestDialog().getWindow().getDecorView()).setChecked(true);
        click(ShadowDialog.getLatestDialog(), STRINGS.getScrobblingExportLoginsExport());
        assertTrue(ScrobblingExportOptIn.holdExport(activity, bundle, false));
        click(ShadowDialog.getLatestDialog(), STRINGS.getScrobblingExportLoginsExport());

        clearSettings();
        importExport(files.get(0));
        assertEquals(HISTORY, BaseAppSettings.settingsSearchEntries.getValue());
        assertEquals("synthetic-token", ScrobblingSettings.listenbrainzToken.getValue());
        assertEquals("synthetic-session", ScrobblingSettings.lastfmSessionKey.getValue());
        assertEquals("synthetic-user", ScrobblingSettings.lastfmUsername.getValue());

        clearSettings();
        importExport(files.get(1));
        assertEquals(HISTORY, BaseAppSettings.settingsSearchEntries.getValue());
        assertEquals("", ScrobblingSettings.listenbrainzToken.getValue());
        assertEquals("", ScrobblingSettings.lastfmSessionKey.getValue());
        assertEquals("", ScrobblingSettings.lastfmUsername.getValue());
    }

    @Test
    public void morpheBackupRestoresHistoryAndLogins() throws Exception {
        JSONObject morphe = new JSONObject()
                .put(HISTORY_KEY, HISTORY)
                .put(SESSION_KEY, "synthetic-session")
                .put(USER_NAME, "synthetic-user")
                .put(TOKEN, "synthetic-token");

        assertTrue(LegacySettingsImport.importBackup(activity, bundle, morphe, true));

        SharedPreferences stored = RuntimeEnvironment.getApplication()
                .getSharedPreferences("reseam." + SettingValues.bundle(), 0);
        assertEquals(HISTORY, stored.getString(HISTORY_KEY, null));
        assertEquals("synthetic-token", stored.getString(TOKEN, null));
        assertEquals("synthetic-session", stored.getString(SESSION_KEY, null));
        assertEquals("synthetic-user", stored.getString(USER_NAME, null));
    }

    private void saveHistoryAndLogins() {
        BaseAppSettings.settingsSearchEntries.setValue(HISTORY);
        ScrobblingSettings.listenbrainzToken.setValue("synthetic-token");
        ScrobblingSettings.lastfmSessionKey.setValue("synthetic-session");
        ScrobblingSettings.lastfmUsername.setValue("synthetic-user");
    }

    /**
     * Removes the four values, as on an install that never saved them: an import keeps a value that is stored, even an
     * empty one. The runtime's settings and the app's preference file are cleared both, as the runtime keeps the
     * preferences of the app it was started with.
     */
    private static void clearSettings() {
        Function1<SharedPreferences.Editor, Unit> remove = editor -> {
            editor.remove(HISTORY_KEY).remove(SESSION_KEY).remove(USER_NAME).remove(TOKEN);
            return Unit.INSTANCE;
        };
        callInstanceMethod(Reseam.bundle(SettingValues.bundle()).getSettings(), "edit$app_reseam_reseam_app_runtime",
                from(Function1.class, remove));
        SharedPreferences.Editor editor = RuntimeEnvironment.getApplication()
                .getSharedPreferences("reseam." + SettingValues.bundle(), 0).edit();
        remove.invoke(editor);
        editor.apply();
    }

    /** The object the runtime writes to the file, after the secret filter the patch runs on it. */
    private JSONObject exportFile() {
        JSONObject file = callStaticMethod(SettingsTransferKt.class, "exported", from(ReseamBundle.class, bundle));
        LegacySettingsImport.removeExportSecrets(file, bundle);
        return file;
    }

    private void importExport(JSONObject file) throws Exception {
        // What the import writes before it shows its toast, which this test environment has no string for.
        callStaticMethod(classNamed("app.reseam.runtime.SettingsExportKt"), "import",
                from(Settings.class, bundle.getSettings()), from(JSONObject.class, file.getJSONObject("settings")));
    }

    private static Class<?> classNamed(String name) {
        try {
            return Class.forName(name);
        } catch (ClassNotFoundException e) {
            throw new AssertionError(e);
        }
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

    private static CheckBox findBox(View view) {
        if (view instanceof CheckBox) return (CheckBox) view;
        if (!(view instanceof ViewGroup)) return null;

        ViewGroup group = (ViewGroup) view;
        for (int i = 0; i < group.getChildCount(); i++) {
            CheckBox found = findBox(group.getChildAt(i));
            if (found != null) return found;
        }
        return null;
    }
}
