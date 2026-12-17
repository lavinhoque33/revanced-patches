// Modified by lavinhoque33, 2026-12-03
// Modified by lavin33, 2026-12-04

package app.morphe.extension.shared.settings;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.LinearLayout;

import java.util.concurrent.atomic.AtomicInteger;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import app.reseam.runtime.OpenPage;
import app.reseam.runtime.Reseam;

/** Port of the fork's search-listener regression for the Reseam host. */
@RunWith(RobolectricTestRunner.class)
@Config(manifest = Config.NONE, sdk = 28)
public class SettingsSearchUiTest {
    private static final String HISTORY = "revanced_settings_search_entries";

    @Test
    public void nativeHandlerRunsBeforeSavingTheQueryAndOnlyOnce() throws Exception {
        Context context = RuntimeEnvironment.getApplication();
        SettingsMigrationTest.installSettingsAssets(context);
        Reseam.init(context);
        var bundle = Reseam.bundle("rvx-lavin");
        var settings = bundle.getSettings();
        settings.setString(HISTORY, "audio ducking");
        var bar = new LinearLayout(context);
        var field = new EditText(context);
        bar.addView(field);
        SettingsSearchUi.install(bar, bundle, bundle.ui(context), new OpenPage("", 0, "", null));
        field.setText("shorts dimming");
        var calls = new AtomicInteger();
        var chained = SettingsSearchUi.chainEditorAction((view, action, event) -> {
            assertEquals("audio ducking", settings.getString(HISTORY, ""));
            calls.incrementAndGet();
            return true;
        });

        assertTrue(chained.onEditorAction(field, EditorInfo.IME_ACTION_SEARCH, null));
        assertEquals(1, calls.get());
        assertEquals("shorts dimming\naudio ducking", settings.getString(HISTORY, ""));
    }

    @Test
    public void queryRestoredByARebuiltPageStaysOutOfHistory() throws Exception {
        Context context = RuntimeEnvironment.getApplication();
        SettingsMigrationTest.installSettingsAssets(context);
        Reseam.init(context);
        var bundle = Reseam.bundle("rvx-lavin");
        var settings = bundle.getSettings();
        settings.setString(HISTORY, "audio ducking");
        var bar = new LinearLayout(context);
        var field = new EditText(context);
        bar.addView(field);
        // After rotation the query may have been typed for an on-device model, so it must stay local.
        SettingsSearchUi.install(bar, bundle, bundle.ui(context), new OpenPage("", 0, "private question", null));
        field.setText("private question");
        var chained = SettingsSearchUi.chainEditorAction((view, action, event) -> true);

        assertTrue(chained.onEditorAction(field, EditorInfo.IME_ACTION_SEARCH, null));
        assertEquals("audio ducking", settings.getString(HISTORY, ""));
    }

    @Test
    public void unrelatedTextInputKeepsItsCallbackAndDoesNotConsumeUnhandledSearch() {
        var field = new EditText(RuntimeEnvironment.getApplication());
        var chained = SettingsSearchUi.chainEditorAction((view, action, event) -> action == EditorInfo.IME_ACTION_DONE);

        assertFalse(chained.onEditorAction(field, EditorInfo.IME_ACTION_SEARCH, null));
        assertTrue(chained.onEditorAction(field, EditorInfo.IME_ACTION_DONE, null));
    }
}
