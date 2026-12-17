// Modified by lavin33, 2026-12-04

package app.morphe.extension.shared.settings;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.content.ClipboardManager;
import android.content.Context;
import android.os.Build;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.Locale;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import app.morphe.extension.shared.utils.Utils;
import app.reseam.runtime.AboutCardKt;
import app.reseam.runtime.Reseam;
import app.reseam.runtime.ReseamBundle;
import app.reseam.runtime.ui.Ui;

@RunWith(RobolectricTestRunner.class)
@Config(manifest = Config.NONE, sdk = 28)
public class RvxSettingsPresentationTest {
    private Context context;
    private ReseamBundle bundle;
    private Ui ui;

    @Before
    public void setUp() throws Exception {
        context = RuntimeEnvironment.getApplication();
        SettingsMigrationTest.installSettingsAssets(context);
        Utils.setContext(context);
        Reseam.init(context);
        bundle = Reseam.bundle("rvx-lavin");
        ui = bundle.ui(context);
    }

    @Test
    public void debugCopyWorksOnTheNativeAboutCardAndKeepsAsciiSdk() {
        Locale previous = Locale.getDefault();
        try {
            Locale.setDefault(Locale.forLanguageTag("ar"));
            var card = (LinearLayout) AboutCardKt.aboutCard(ui, bundle);
            RvxSettingsUi.centerAbout(card, ui, bundle, 0);
            var actions = (LinearLayout) card.getChildAt(card.getChildCount() - 1);
            assertTrue(actions.getChildAt(0).performClick());
            assertTrue(clipboard().contains("(SDK " + Build.VERSION.SDK_INT + ")"));
        } finally {
            Locale.setDefault(previous);
        }
    }

    @Test
    public void longPressCopiesOnlyReadOnlyPatchInformation() {
        var heading = new TextView(context);
        heading.setText("App info");
        var name = ui.listItem("App").supporting("YouTube");
        var version = ui.listItem("RVX Patches").supporting("1.59.0");
        var action = ui.listItem("Share").supporting("Other text");
        RvxSettingsUi.enablePatchInfoCopy(name, "revanced_app_name");
        RvxSettingsUi.enablePatchInfoCopy(version, "revanced_patches_version");
        RvxSettingsUi.enablePatchInfoCopy(action, "share");
        assertFalse(action.isLongClickable());
        assertTrue(version.performLongClick());
        assertEquals("RVX Patches: 1.59.0", clipboard());

        var scroll = new ScrollView(context);
        var body = new LinearLayout(context);
        var content = new LinearLayout(context);
        scroll.addView(body);
        body.addView(content);
        // Reseam puts a section's label inside its group, above the rows.
        var group = ui.itemGroup();
        group.addView(heading);
        content.addView(group.add(name).add(action).add(version));
        RvxSettingsUi.enablePatchInfoSectionCopy(scroll, "revanced_preference_screen_patch_information");
        assertTrue(heading.performLongClick());
        assertEquals("App info\nApp: YouTube\nRVX Patches: 1.59.0", clipboard());
    }

    @Test
    public void savingAColorPromotesThePreviousAndNewColorsWithoutDuplicateRgb() {
        String key = "sb_sponsor_color";
        String history = "revanced_settings_color_history";
        var settings = bundle.getSettings();
        settings.setString(history, "#20123456,#778899,#AB123456,malformed");
        settings.setColor(key, 0xFF778899);
        var save = RvxColorHistory.afterSave(() -> settings.setColor(key, 0x80123456), bundle, key, 0);
        save.run();
        assertEquals("#80123456,#778899", settings.getString(history, ""));
        RvxColorHistory.afterSave(() -> {}, bundle, key, 0).run();
        assertEquals("#80123456,#778899", settings.getString(history, ""));
    }

    private String clipboard() {
        return context.getSystemService(ClipboardManager.class).getPrimaryClip().getItemAt(0).getText().toString();
    }
}
