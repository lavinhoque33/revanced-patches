// Modified by lavinhoque33, 2026-12-04.

package app.morphe.extension.shared.settings;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.robolectric.util.ReflectionHelpers.ClassParameter.from;
import static org.robolectric.util.ReflectionHelpers.callConstructor;
import static org.robolectric.util.ReflectionHelpers.callInstanceMethod;

import android.content.Context;
import android.content.ContextWrapper;
import android.content.res.AssetManager;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import app.reseam.runtime.Reseam;
import app.reseam.runtime.ReseamBundle;
import app.reseam.runtime.ui.ListItem;

@RunWith(RobolectricTestRunner.class)
@Config(manifest = Config.NONE, sdk = 28)
public class SettingsPageSearchTest {
    private ReseamBundle bundle;
    private NavigableSearch search;
    private LinearLayout results;
    private EditText field;

    @Before
    public void setUp() throws Exception {
        Context app = RuntimeEnvironment.getApplication();
        Path archive = Files.createTempFile(app.getCacheDir().toPath(), "page-search", ".zip");
        String schemaPath = "reseam/rvx-lavin/settings.json";
        var schema = new JSONObject(Files.readString(Path.of("build/reseam/test/settings", schemaPath)));
        schema.put("pages", new JSONArray("""
                [{"id":"player","title":{"text":"Player"}},
                 {"id":"translations","title":{"text":"Live chat translation"},
                  "summary":{"text":"Translate messages while watching"}, "parent":"player"},
                 {"id":"information","title":{"text":"Patch information"}},
                 {"id":"advanced","title":{"text":"Advanced"}}]
                """));
        schema.put("sections", new JSONArray("""
                [{"page":"translations", "title":{"text":"Translation options"}, "settings":[]},
                 {"page":"information", "title":{"text":"App info"}, "settings":[]},
                 {"page":"advanced", "settings":[{
                   "key":"auto_downloads","type":"toggle","default":true,"restart":false,"code":[],
                   "title":{"text":"Android Auto downloaded playlists"},"summary":null,"icon":null,
                   "enabledBy":null,"summaryOn":null,"summaryOff":null,"covers":[]}]}]
                """));
        try (var zip = new ZipOutputStream(Files.newOutputStream(archive))) {
            zip.putNextEntry(new ZipEntry("assets/" + schemaPath));
            zip.write(schema.toString().getBytes(StandardCharsets.UTF_8));
        }
        AssetManager assets = callConstructor(AssetManager.class);
        assertTrue((int) callInstanceMethod(assets, "addAssetPath", from(String.class, archive.toString())) > 0);
        Context context = new ContextWrapper(app) {
            @Override public Context getApplicationContext() { return this; }
            @Override public AssetManager getAssets() { return assets; }
        };
        Reseam.init(context);
        bundle = Reseam.bundle("rvx-lavin");
        var parent = new LinearLayout(context);
        search = new NavigableSearch(context);
        field = new EditText(context);
        search.addView(field);
        results = new LinearLayout(context);
        parent.addView(search);
        parent.addView(results);
        parent.addView(new LinearLayout(context));
        SettingsSearchUi.install(search, bundle, bundle.ui(context));
    }

    @Test
    public void liveChatMatchesPageTitleAndTranslateMatchesItsSummary() {
        for (String query : List.of("live chat", "translate")) {
            results.removeAllViews();
            show(query);
            var rows = rowsIn(results);
            assertEquals(1, rows.size());
            assertTrue(rows.get(0).performClick());
            assertEquals("translations", search.opened);
        }
    }

    @Test
    public void directRowsStayFirstAndParentQueriesDoNotFloodWithDescendants() {
        var direct = bundle.ui(search.getContext()).listItem("Always show player controls");
        SettingsSearchUi.tagRow(direct, "controls");
        results.addView(direct);
        show("player");
        var rows = rowsIn(results);
        assertEquals(2, rows.size());
        assertEquals(direct, rows.get(0));
        assertTrue(rows.get(1).performClick());
        assertEquals("player", search.opened);
    }

    @Test
    public void sectionMatchesOpenTheContainingPage() {
        for (String query : List.of("App info", "patch information")) {
            results.removeAllViews();
            show(query);
            var rows = rowsIn(results);
            assertEquals(1, rows.size());
            assertTrue(rows.get(0).performClick());
            assertEquals("information", search.opened);
        }
    }

    @Test
    public void settingTitleCanOpenItsFinalPageEvenWithoutANativeHit() {
        show("auto");
        var rows = rowsIn(results);
        assertEquals(1, rows.size());
        assertTrue(rows.get(0).performClick());
        assertEquals("advanced", search.opened);
    }

    @Test
    public void settingTitleDoesNotDuplicateANativeEditableResult() {
        var direct = bundle.ui(search.getContext()).listItem("Android Auto downloaded playlists");
        SettingsSearchUi.tagRow(direct, "auto_downloads");
        results.addView(direct);
        show("auto");
        assertEquals(List.of(direct), rowsIn(results));
        assertTrue(direct.performLongClick());
        assertEquals("advanced", search.opened);
    }

    private void show(String query) {
        field.setText(query);
        SettingsSearchUi.bindResults(results, bundle);
    }

    private static List<ListItem> rowsIn(View view) {
        List<ListItem> rows = new ArrayList<>();
        if (view instanceof ListItem row) {
            rows.add(row);
        } else if (view instanceof ViewGroup group) {
            for (int i = 0; i < group.getChildCount(); i++) rows.addAll(rowsIn(group.getChildAt(i)));
        }
        return rows;
    }

    private static final class NavigableSearch extends LinearLayout implements SettingsSearchUi.Navigator {
        String opened;

        NavigableSearch(Context context) {
            super(context);
        }

        @Override
        public void patch_openPage(String page) {
            opened = page;
        }
    }
}
