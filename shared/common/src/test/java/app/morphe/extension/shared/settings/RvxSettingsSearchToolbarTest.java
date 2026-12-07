/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0.
 * Written by lavinhoque33, 2026-12-05.
 * Modified by lavinhoque33, 2026-12-04.
 */

package app.morphe.extension.shared.settings;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;

import java.util.concurrent.atomic.AtomicInteger;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import app.reseam.runtime.Reseam;
import app.reseam.runtime.ui.Icons;
import kotlin.Unit;

@RunWith(RobolectricTestRunner.class)
@Config(manifest = Config.NONE, sdk = {26, 34})
public class RvxSettingsSearchToolbarTest {
    @Test
    public void idlePillOpensSearchAndClosingRestoresShortcuts() throws Exception {
        try (var controller = Robolectric.buildActivity(Activity.class).setup()) {
            var activity = controller.get();
            SettingsMigrationTest.installSettingsAssets(activity);
            Reseam.init(activity);
            var ui = Reseam.bundle("rvx-lavin").ui(activity);
            var search = new EditText(activity);
            var bar = ui.topBar("Settings", () -> {});
            bar.action(Icons.LANGUAGE, "Language", view -> {});
            View language = bar.getChildAt(2);
            var opens = new AtomicInteger();
            var toolbar = new RvxSettingsSearchToolbar(bar, search, ui, "My RVX settings",
                    "Search My RVX settings", () -> {
                opens.incrementAndGet();
                return Unit.INSTANCE;
            });
            activity.setContentView(bar);

            var pill = (Button) bar.getChildAt(1);
            assertEquals("My RVX settings", pill.getText().toString());
            assertEquals("Search My RVX settings", pill.getContentDescription());
            assertFalse(pill.onCheckIsTextEditor());
            assertEquals(View.GONE, search.getVisibility());
            assertEquals(View.VISIBLE, language.getVisibility());
            assertEquals(0, opens.get());
            assertTrue(pill.performClick());
            assertEquals(1, opens.get());

            toolbar.setSearching(true);
            assertEquals(View.GONE, pill.getVisibility());
            assertEquals(View.GONE, language.getVisibility());
            assertEquals(View.VISIBLE, search.getVisibility());

            toolbar.setSearching(false);
            assertEquals(View.VISIBLE, pill.getVisibility());
            assertEquals(View.VISIBLE, language.getVisibility());
            assertEquals(View.GONE, search.getVisibility());
            assertEquals(1, opens.get());
        }
    }

    @Test
    public void idlePillTakesTheHeightAndCornerRadiusOfTheSearchBarThatReplacesIt() throws Exception {
        try (var controller = Robolectric.buildActivity(Activity.class).setup()) {
            var activity = controller.get();
            SettingsMigrationTest.installSettingsAssets(activity);
            Reseam.init(activity);
            var ui = Reseam.bundle("rvx-lavin").ui(activity);
            var bar = ui.topBar("Settings", () -> {});
            var searchBar = ui.searchBar("Search settings");
            new RvxSettingsSearchToolbar(bar, searchBar, ui, "My RVX settings", "Search My RVX settings",
                    () -> Unit.INSTANCE);

            var pill = (Button) bar.getChildAt(1);
            var pillShape = (GradientDrawable) ((RippleDrawable) pill.getBackground()).getDrawable(0);
            var searchBarShape = (GradientDrawable) searchBar.getBackground();

            assertEquals(searchBar.getMinimumHeight(), pill.getLayoutParams().height);
            assertArrayEquals(searchBarShape.getCornerRadii(), pillShape.getCornerRadii(), 0f);
        }
    }
}
