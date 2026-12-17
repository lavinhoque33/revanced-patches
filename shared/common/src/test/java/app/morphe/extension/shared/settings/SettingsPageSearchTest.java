/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0.
 * Modified by lavin33, 2026-12-04
 */

package app.morphe.extension.shared.settings;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotSame;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;
import static org.robolectric.util.ReflectionHelpers.ClassParameter.from;
import static org.robolectric.util.ReflectionHelpers.callConstructor;
import static org.robolectric.util.ReflectionHelpers.callInstanceMethod;
import static org.robolectric.util.ReflectionHelpers.getField;
import static org.robolectric.util.ReflectionHelpers.getStaticField;
import static org.robolectric.util.ReflectionHelpers.setField;
import static org.robolectric.util.ReflectionHelpers.setStaticField;

import android.app.Activity;
import android.content.Context;
import android.content.ContextWrapper;
import android.content.res.AssetManager;
import android.os.Looper;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.After;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import app.reseam.runtime.OpenPage;
import app.reseam.runtime.Reseam;
import app.reseam.runtime.RuntimeStrings;
import app.reseam.runtime.ReseamBundle;
import app.reseam.runtime.SettingRows;
import app.reseam.runtime.ui.ListItem;

/** Search results of an RVX page: ranked rows per section, page results, and where opening a result goes. */
@RunWith(RobolectricTestRunner.class)
@Config(manifest = Config.NONE, sdk = 28)
public class SettingsPageSearchTest {
    private ReseamBundle bundle;
    private NavigableSearch search;
    private LinearLayout results;
    private View content;
    private TextView empty;
    private SettingRows rows;
    private EditText field;
    private Map<Object, Object> bundles;
    private Map<Object, Object> stringTables;
    private Map<Object, Object> savedBundles;
    private Map<Object, Object> savedStringTables;
    private Object savedApp;
    private Object savedRuntimeOrder;
    private Object runtimeTable;

    /** Reseam keeps its first application, bundles and string tables per sandbox; swap them for this schema. */
    private void isolateReseam() throws Exception {
        bundles = getStaticField(Reseam.class, "bundles");
        stringTables = getStaticField(Class.forName("app.reseam.runtime.StringTableKt"), "stringTables");
        runtimeTable = getStaticField(RuntimeStrings.class, "table");
        savedBundles = new HashMap<>(bundles);
        savedStringTables = new HashMap<>(stringTables);
        savedApp = getStaticField(Reseam.class, "app");
        savedRuntimeOrder = getField(runtimeTable, "order");
        bundles.clear();
        stringTables.clear();
        setStaticField(Reseam.class, "app", null);
        setField(runtimeTable, "order", null);
    }

    @After
    public void restoreReseam() {
        if (bundles == null) return;
        bundles.clear();
        bundles.putAll(savedBundles);
        stringTables.clear();
        stringTables.putAll(savedStringTables);
        setStaticField(Reseam.class, "app", savedApp);
        setField(runtimeTable, "order", savedRuntimeOrder);
    }

    private void open(String page) throws Exception {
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
                 {"page":"advanced", "title":{"text":"Downloads"}, "settings":[%s, %s]},
                 {"page":"player", "title":{"text":"Repeated"}, "settings":[%s]},
                 {"page":"player", "title":{"text":"Repeated again"}, "settings":[%s]}]
                """.formatted(
                toggle("auto_downloads", "Android Auto downloaded playlists", null),
                toggle("auto_sync", "Auto sync", "auto_downloads"),
                toggle("auto_resume", "Auto resume", null),
                toggle("auto_resume", "Auto resume", null))));
        // One row of every kind the real YouTube and Music schemas use, with every optional text left out, in a
        // section without a title, as the shipped schemas have them.
        try (var rows = getClass().getResourceAsStream("search-null-text-rows.json")) {
            var textless = new JSONObject().put("page", "advanced").put("title", JSONObject.NULL)
                    .put("settings", new JSONArray(new String(rows.readAllBytes(), StandardCharsets.UTF_8)));
            schema.getJSONArray("sections").put(textless);
        }
        try (var zip = new ZipOutputStream(Files.newOutputStream(archive))) {
            zip.putNextEntry(new ZipEntry("assets/" + schemaPath));
            zip.write(schema.toString().getBytes(StandardCharsets.UTF_8));
            zip.putNextEntry(new ZipEntry("assets/reseam/runtime/strings/default.json"));
            // Reseam keeps the first runtime table it loads, so carry the strings other tests read as well.
            zip.write(("{\"engine\":\"Powered by %s\",\"back\":\"Back\",\"clear_search\":\"Clear search\","
                    + "\"open\":\"Open\",\"open_section\":\"Open %s\",\"no_search_results\":\"No results\"}")
                    .getBytes(StandardCharsets.UTF_8));
        }
        AssetManager assets = callConstructor(AssetManager.class);
        assertTrue((int) callInstanceMethod(assets, "addAssetPath", from(String.class, archive.toString())) > 0);
        Context context = new ContextWrapper(app) {
            @Override public Context getApplicationContext() { return this; }
            @Override public AssetManager getAssets() { return assets; }
        };
        isolateReseam();
        Reseam.init(context);
        bundle = Reseam.bundle("rvx-lavin");
        context.getSharedPreferences("reseam.rvx-lavin", Context.MODE_PRIVATE).edit()
                .putBoolean("auto_downloads", false).commit();

        var ui = bundle.ui(context);
        var scroll = new ScrollView(context);
        var body = new LinearLayout(context);
        scroll.addView(body);
        search = new NavigableSearch(context);
        field = new EditText(context);
        search.addView(field);
        content = new LinearLayout(context);
        empty = new TextView(context);
        rows = new SettingRows(bundle, ui);
        results = new LinearLayout(context);
        SettingsSearchUi.prepareResults(results);
        SettingsSearchUi.install(search, bundle, ui, new OpenPage(page, 0, "", null));
        body.addView(search);
        body.addView(results);
        body.addView(content);
    }

    private static String toggle(String key, String title, String enabledBy) {
        return """
                {"key":"%s","type":"toggle","default":true,"restart":false,"code":[],
                 "title":{"text":"%s"},"summary":null,"icon":null,"enabledBy":%s,
                 "summaryOn":null,"summaryOff":null,"covers":[]}
                """.formatted(key, title, enabledBy == null ? "null" : "\"" + enabledBy + "\"");
    }

    @Test
    public void pageTitleAndSummaryMatchesOpenTheirPage() throws Exception {
        open("");
        for (String query : List.of("live chat", "translate")) {
            show(query);
            var found = rowsIn(results);
            assertEquals(1, found.size());
            assertTrue(found.get(0).performClick());
            assertEquals("translations", search.opened);
        }
    }

    @Test
    public void sectionTitleMatchesOpenTheContainingPage() throws Exception {
        open("");
        show("App info");
        var found = rowsIn(results);
        assertEquals(1, found.size());
        assertTrue(found.get(0).performClick());
        assertEquals("information", search.opened);
    }

    @Test
    public void openButtonAndLongPressRevealTheRowOnItsPage() throws Exception {
        open("");
        show("android auto");
        var found = rowsIn(results);
        assertEquals(1, found.size());
        assertTrue(found.get(0).performLongClick());
        assertEquals("advanced", search.opened);

        search.opened = null;
        assertTrue(openButtons(results).get(0).performClick());
        assertEquals("advanced", search.opened);
    }

    @Test
    public void greyedMatchFollowsTheRowThatEnablesIt() throws Exception {
        open("");
        show("sync");
        var found = rowsIn(results);
        assertEquals(2, found.size());
        assertTrue(found.get(0).isEnabled());
        assertFalse(found.get(1).isEnabled());
    }

    @Test
    public void longPressOnAGreyedMatchOpensItsPageButAShortTouchDoesNot() throws Exception {
        open("");
        show("sync");
        var greyed = rowsIn(results).get(1);
        assertFalse(greyed.isEnabled());
        // A touch never starts Android's own long press on a disabled view, so the group has to notice it.
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        activity.setContentView((View) results.getParent().getParent());
        shadowOf(Looper.getMainLooper()).idle();

        var holder = (ViewGroup) results.getChildAt(0);
        float x = greyed.getLeft() + greyed.getWidth() / 2f;
        float y = ((View) greyed.getParent()).getTop() + greyed.getTop() + greyed.getHeight() / 2f;
        assertTrue(greyed.getHeight() > 0);

        touch(holder, MotionEvent.ACTION_DOWN, x, y);
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(ViewConfiguration.getTapTimeout()));
        touch(holder, MotionEvent.ACTION_UP, x, y);
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(ViewConfiguration.getLongPressTimeout() * 2L));
        assertNull(search.opened);

        touch(holder, MotionEvent.ACTION_DOWN, x, y);
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(ViewConfiguration.getLongPressTimeout() + 50L));
        assertEquals("advanced", search.opened);
        touch(holder, MotionEvent.ACTION_UP, x, y);
    }

    private static void touch(View target, int action, float x, float y) {
        long now = SystemClock.uptimeMillis();
        MotionEvent event = MotionEvent.obtain(now, now, action, x, y, 0);
        target.dispatchTouchEvent(event);
        event.recycle();
    }

    @Test
    public void repeatedKeyKeepsOneRowPerPlacementAndCurrentPageComesFirst() throws Exception {
        open("player");
        show("auto");
        var found = rowsIn(results);
        assertEquals(4, found.size());
        assertNotSame(found.get(0), found.get(1));
        assertEquals(3, openButtons(results).size());
    }

    @Test
    public void resultOnTheCurrentPageLeavesSearchWithoutOpeningAPage() throws Exception {
        open("player");
        field.setText("auto resume");
        show("auto resume");
        assertTrue(rowsIn(results).get(0).performLongClick());
        assertNull(search.opened);
        assertEquals("", field.getText().toString());
    }

    @Test
    public void rowsWithoutTitleOrSummaryAreIndexedWithoutCrashingAndMatchByOptionName() throws Exception {
        open("");
        show("settings name entry 2");
        var found = rowsIn(results);
        assertEquals(1, found.size());

        show("null text");
        assertEquals(empty, results.getChildAt(0));
        for (var placement : SettingsSearchIndex.of(bundle).catalog()) {
            assertFalse(placement.getKey().startsWith("null_text_") && !placement.getKey().equals("null_text_choice"));
        }
    }

    @Test
    public void noMatchShowsTheEmptyMessageAndBlankQueryShowsThePage() throws Exception {
        open("");
        show("zzzz");
        assertEquals(View.VISIBLE, results.getVisibility());
        assertEquals(empty, results.getChildAt(0));
        assertEquals(View.GONE, content.getVisibility());

        show(" ");
        assertEquals(View.GONE, results.getVisibility());
        assertEquals(View.VISIBLE, content.getVisibility());
    }

    private void show(String query) {
        assertTrue(SettingsSearchUi.showResults(results, content, rows, empty, bundle, query));
    }

    private static List<ListItem> rowsIn(View view) {
        List<ListItem> found = new ArrayList<>();
        if (view instanceof ListItem row) {
            found.add(row);
        } else if (view instanceof ViewGroup group) {
            for (int i = 0; i < group.getChildCount(); i++) found.addAll(rowsIn(group.getChildAt(i)));
        }
        return found;
    }

    private static List<TextView> openButtons(View view) {
        List<TextView> found = new ArrayList<>();
        if (view instanceof TextView text && "Open".contentEquals(text.getText())) {
            found.add(text);
        } else if (view instanceof ViewGroup group && !(view instanceof ListItem)) {
            for (int i = 0; i < group.getChildCount(); i++) found.addAll(openButtons(group.getChildAt(i)));
        }
        return found;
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
