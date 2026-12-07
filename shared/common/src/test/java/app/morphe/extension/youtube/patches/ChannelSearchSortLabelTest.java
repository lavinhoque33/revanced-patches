/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0 or later.
 * Written by lavinhoque33, 2026-12-04.
 */
package app.morphe.extension.youtube.patches;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.HashSet;
import java.util.Set;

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
    @Before
    public void setUp() throws Exception {
        var application = RuntimeEnvironment.getApplication();
        SettingsMigrationTest.installSettingsAssets(application);
        Reseam.init(application);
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
