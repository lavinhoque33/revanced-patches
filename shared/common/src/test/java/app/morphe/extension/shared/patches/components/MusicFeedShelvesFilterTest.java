/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0 or later.
 * Written by lavinhoque33, 2026-12-05.
 */
package app.morphe.extension.shared.patches.components;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.content.pm.PackageInfo;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;

import app.morphe.extension.music.patches.MusicTestEnv;
import app.morphe.extension.music.patches.components.LayoutComponentsFilter;
import app.morphe.extension.music.settings.GeneralSettings;
import app.morphe.extension.shared.utils.Utils;
import app.reseam.runtime.ToggleValue;

@RunWith(RobolectricTestRunner.class)
@Config(manifest = Config.NONE, sdk = 28)
public class MusicFeedShelvesFilterTest {
    /**
     * Settings need the application context, which a test only sets in {@link #setUp()},
     * so they must not be read by a static initializer of the test class.
     */
    private static ToggleValue[] feedShelfSettings() {
        return new ToggleValue[]{
                GeneralSettings.hideAskForMusicShelf,
                GeneralSettings.hideHorizontalShelves,
                GeneralSettings.hideListShelves,
                GeneralSettings.hideNewFromShelf
        };
    }

    @Before
    public void setUp() throws Exception {
        var application = RuntimeEnvironment.getApplication();
        MusicTestEnv.install(application);

        PackageInfo packageInfo = new PackageInfo();
        packageInfo.packageName = application.getPackageName();
        packageInfo.versionName = "9.40.51";
        packageInfo.applicationInfo = application.getApplicationInfo();
        Shadows.shadowOf(application.getPackageManager()).installPackage(packageInfo);

        Utils.setContext(application);

        for (ToggleValue setting : feedShelfSettings()) {
            setting.setValue(false);
        }
    }

    private static StringFilterGroup group(ToggleValue setting) {
        Filter filter = new LayoutComponentsFilter();
        return filter.pathCallbacks.stream()
                .filter(group -> group.setting == setting)
                .findFirst().orElseThrow();
    }

    private static void assertOptInTargetsOnly(ToggleValue setting, String identifier, String... nearNames) {
        String shelfPath = "root|" + identifier + ".eml-fe|0123456789abcdef|CellType|child.eml-js|";
        assertFalse(group(setting).check(shelfPath).isFiltered());

        setting.setValue(true);
        StringFilterGroup enabled = group(setting);
        assertTrue(enabled.check(shelfPath).isFiltered());
        assertTrue(enabled.check(identifier + ".eml-fe|0123456789abcdef|").isFiltered());

        for (String nearName : nearNames) {
            assertFalse(nearName, enabled.check("root|" + nearName + "|").isFiltered());
        }
    }

    @Test
    public void shelvesAreVisibleByDefault() {
        for (ToggleValue setting : feedShelfSettings()) {
            assertFalse(setting.getKey(), setting.getValue());
        }
    }

    @Test
    public void horizontalShelvesOptInTargetsOnlyHorizontalShelf() {
        assertOptInTargetsOnly(
                GeneralSettings.hideHorizontalShelves,
                "music_horizontal_shelf",
                "horizontal_shelf.eml-fe|",
                "music_horizontal_action_card.eml-fe|",
                "music_grid_item_carousel.eml-fe|"
        );
    }

    @Test
    public void listShelvesOptInTargetsOnlyListItemCarousel() {
        assertOptInTargetsOnly(
                GeneralSettings.hideListShelves,
                "music_list_item_carousel",
                "music_list_item_carousel_ghost_state",
                "music_list_item.eml-fe|",
                "music_responsive_list_item.eml-fe|"
        );
    }

    @Test
    public void newFromShelfOptInTargetsOnlyActionCardShelf() {
        assertOptInTargetsOnly(
                GeneralSettings.hideNewFromShelf,
                "music_action_card_shelf",
                "music_action_card.eml-fe|",
                "action_card_shelf.eml-fe|",
                "music_container_card_shelf.eml-fe|"
        );
    }

    @Test
    public void askForMusicOptInTargetsOnlySuggestionCardCarousel() {
        assertOptInTargetsOnly(
                GeneralSettings.hideAskForMusicShelf,
                "music_suggestion_card_carousel",
                "music_suggestion_card.eml-fe|",
                "suggestion_card_carousel.eml-fe|",
                "music_grid_item_carousel.eml-fe|"
        );
    }

    @Test
    public void everyShelfSettingHasItsOwnPathGroup() {
        Filter filter = new LayoutComponentsFilter();
        for (ToggleValue setting : feedShelfSettings()) {
            long groups = filter.pathCallbacks.stream().filter(group -> group.setting == setting).count();
            assertEquals(setting.getKey(), 1, groups);
        }
        assertTrue(filter.identifierCallbacks.stream()
                .noneMatch(callback -> callback.setting == GeneralSettings.hideHorizontalShelves
                        || callback.setting == GeneralSettings.hideListShelves
                        || callback.setting == GeneralSettings.hideNewFromShelf));
    }
}
