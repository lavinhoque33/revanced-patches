/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0 or later.
 * Written by lavinhoque33, 2026-12-04.
 */
package app.morphe.extension.youtube.patches;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.robolectric.util.ReflectionHelpers.getStaticField;
import static org.robolectric.util.ReflectionHelpers.setStaticField;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import app.morphe.extension.shared.settings.SettingsMigrationTest;
import app.morphe.extension.youtube.patches.ChannelSearchPatch.SortOption;
import app.reseam.runtime.Reseam;

@RunWith(RobolectricTestRunner.class)
@Config(manifest = Config.NONE, sdk = 28)
public class ChannelSearchSortLabelTest {
    private Map<Object, Object> bundles;
    private Map<Object, Object> stringTables;
    private Map<Object, Object> savedBundles;
    private Map<Object, Object> savedStringTables;
    private Object savedApp;

    @Before
    public void setUp() throws Exception {
        var application = RuntimeEnvironment.getApplication();
        // Reseam keeps the first application and its loaded string tables for the whole Robolectric sandbox, so an
        // earlier test class would hide the YouTube strings installed below. They are put back afterwards for the
        // classes that rely on that state.
        bundles = getStaticField(Reseam.class, "bundles");
        stringTables = getStaticField(Class.forName("app.reseam.runtime.StringTableKt"), "stringTables");
        savedBundles = new HashMap<>(bundles);
        savedStringTables = new HashMap<>(stringTables);
        savedApp = getStaticField(Reseam.class, "app");
        bundles.clear();
        stringTables.clear();
        setStaticField(Reseam.class, "app", null);
        SettingsMigrationTest.installSettingsAssets(application);
        Reseam.init(application);
    }

    @After
    public void restoreReseamState() {
        bundles.clear();
        bundles.putAll(savedBundles);
        stringTables.clear();
        stringTables.putAll(savedStringTables);
        setStaticField(Reseam.class, "app", savedApp);
    }

    @Test
    public void sortButtonShowsTheLocalizedNameWithTheDropDownArrow() {
        assertEquals("Relevance  ▼", SortOption.RELEVANCE.buttonText());
    }

    @Test
    public void everySortHasItsOwnReadableName() {
        Set<String> names = new HashSet<>();
        for (SortOption option : SortOption.values()) {
            String label = option.label();

            assertFalse(option + " has no name", label.isBlank());
            assertFalse(option + " shows an object instead of a name: " + label, label.contains("@"));
            assertTrue(option + " repeats a name: " + label, names.add(label));
            assertEquals(label + "  ▼", option.buttonText());
        }
    }
}
