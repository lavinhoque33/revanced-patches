/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0.
 * Modified by lavin33, 2026-12-04.
 * Written by lavin33, 2026-12-04.
 */

package app.morphe.extension.music.settings.preference;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.app.Application;
import android.content.Context;
import android.content.pm.PackageInfo;
import android.os.Bundle;
import android.preference.Preference;
import android.preference.PreferenceCategory;
import android.preference.PreferenceFragment;
import android.preference.PreferenceScreen;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.util.ReflectionHelpers;
import org.robolectric.util.ReflectionHelpers.ClassParameter;

import java.util.ArrayList;
import java.util.List;

import app.morphe.extension.music.settings.Settings;
import app.morphe.extension.shared.settings.search.BaseSearchResultItem;
import app.morphe.extension.shared.utils.StringRef;
import app.morphe.extension.shared.utils.Utils;

/** The spacing sliders have a row of their own only while no glass preview dialog holds them. */
@RunWith(RobolectricTestRunner.class)
@Config(manifest = Config.NONE, sdk = 28)
@SuppressWarnings("deprecation")
public class MusicGlassSpacingRowsTest {
    private PreferenceCategory category;
    private MusicGlassSpacingRows rows;

    public static class Host extends PreferenceFragment {
        @Override
        public void onCreate(Bundle savedInstanceState) {
            super.onCreate(savedInstanceState);
            setPreferenceScreen(getPreferenceManager().createPreferenceScreen(getActivity()));
        }
    }

    @Before
    public void setUp() {
        installApp();
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        Utils.setContext(activity);
        reset();

        Host host = new Host();
        activity.getFragmentManager().beginTransaction().add(android.R.id.content, host).commit();
        activity.getFragmentManager().executePendingTransactions();
        PreferenceScreen screen = host.getPreferenceScreen();
        category = new PreferenceCategory(activity);
        screen.addPreference(category);
        for (String key : new String[]{"first", Settings.NAVIGATION_BAR_BOTTOM_SPACING.key,
                Settings.NAVIGATION_BAR_MINIPLAYER_GAP.key, "last"}) {
            Preference preference = new Preference(activity);
            preference.setKey(key);
            category.addPreference(preference);
        }
        rows = new MusicGlassSpacingRows(screen);
        rows.update();
    }

    /**
     * The settings read the version of the app when their class is first used, which any test of the run may do.
     */
    private static void installApp() {
        Application app = RuntimeEnvironment.getApplication();
        PackageInfo info = new PackageInfo();
        info.packageName = app.getPackageName();
        info.versionName = "9.50.51";
        info.applicationInfo = app.getApplicationInfo();
        Shadows.shadowOf(app.getPackageManager()).installPackage(info);
        Utils.setContext(app);
    }

    @After
    public void reset() {
        Settings.NAVIGATION_BAR_GLASS.resetToDefault();
        Settings.MINIPLAYER_GLASS.resetToDefault();
        Settings.HIDE_NAVIGATION_BAR.resetToDefault();
    }

    @Test
    public void rowsLeaveAndReturnInPlaceAsTheGlassStylesAreSwitched() {
        assertRows("first", Settings.NAVIGATION_BAR_BOTTOM_SPACING.key,
                Settings.NAVIGATION_BAR_MINIPLAYER_GAP.key, "last");

        Settings.NAVIGATION_BAR_GLASS.save(true);
        assertTrue(rows.update());
        assertRows("first", Settings.NAVIGATION_BAR_MINIPLAYER_GAP.key, "last");

        Settings.MINIPLAYER_GLASS.save(true);
        assertTrue(rows.update());
        assertRows("first", "last");
        assertFalse(rows.update());

        Settings.NAVIGATION_BAR_GLASS.save(false);
        rows.update();
        assertRows("first", Settings.NAVIGATION_BAR_BOTTOM_SPACING.key, "last");

        Settings.MINIPLAYER_GLASS.save(false);
        rows.update();
        assertRows("first", Settings.NAVIGATION_BAR_BOTTOM_SPACING.key,
                Settings.NAVIGATION_BAR_MINIPLAYER_GAP.key, "last");
    }

    @Test
    public void returningRowIsDisabledWhileTheNavigationBarIsHidden() {
        Settings.NAVIGATION_BAR_GLASS.save(true);
        rows.update();

        Settings.HIDE_NAVIGATION_BAR.save(true);
        Settings.NAVIGATION_BAR_GLASS.save(false);
        rows.update();

        assertFalse(category.findPreference(Settings.NAVIGATION_BAR_BOTTOM_SPACING.key).isEnabled());
    }

    @Test
    public void spacingControlsAreFoundByNameOnTheDialogRowOrOnTheirOwnRow() {
        Context context = category.getContext();
        Preference barStyle = new MusicGlassNavigationBarPreference(context, null);
        barStyle.setKey("bar_style");
        Preference miniplayerStyle = new MusicGlassMiniplayerPreference(context, null);
        miniplayerStyle.setKey("miniplayer_style");
        List<Preference> styles = List.of(barStyle, miniplayerStyle);

        final String spacing = StringRef.str("morphe_music_navigation_bar_bottom_spacing_title");
        final String gap = StringRef.str("morphe_music_navigation_bar_miniplayer_gap_title");
        category.findPreference(Settings.NAVIGATION_BAR_BOTTOM_SPACING.key).setTitle(spacing);
        category.findPreference(Settings.NAVIGATION_BAR_MINIPLAYER_GAP.key).setTitle(gap);

        assertEquals(List.of(Settings.NAVIGATION_BAR_BOTTOM_SPACING.key), found(styles, spacing));
        assertEquals(List.of(Settings.NAVIGATION_BAR_MINIPLAYER_GAP.key), found(styles, gap));

        Settings.NAVIGATION_BAR_GLASS.save(true);
        Settings.MINIPLAYER_GLASS.save(true);
        rows.update();
        assertEquals(List.of("bar_style"), found(styles, spacing));
        assertEquals(List.of("miniplayer_style"), found(styles, gap));

        Settings.NAVIGATION_BAR_GLASS.save(false);
        rows.update();
        assertEquals(List.of(Settings.NAVIGATION_BAR_BOTTOM_SPACING.key), found(styles, spacing));
        assertEquals(List.of("miniplayer_style"), found(styles, gap));
    }

    /**
     * @return The keys of the rows a search for the query finds, of the style rows and the rows on the screen.
     */
    private List<String> found(List<Preference> styles, String query) {
        List<Preference> preferences = new ArrayList<>(styles);
        for (int i = 0; i < category.getPreferenceCount(); i++) preferences.add(category.getPreference(i));

        List<String> keys = new ArrayList<>();
        for (Preference preference : preferences) {
            Object item = ReflectionHelpers.callConstructor(BaseSearchResultItem.PreferenceSearchItem.class,
                    ClassParameter.from(Preference.class, preference),
                    ClassParameter.from(String.class, ""),
                    ClassParameter.from(List.class, List.of()));
            final boolean matches = ReflectionHelpers.callInstanceMethod(item, "matchesQuery",
                    ClassParameter.from(String.class, query));
            if (matches) keys.add(preference.getKey());
        }
        return keys;
    }

    private void assertRows(String... keys) {
        List<String> shown = new ArrayList<>();
        // The order the screen shows, which is not the order of adding.
        List<Preference> preferences = new ArrayList<>();
        for (int i = 0; i < category.getPreferenceCount(); i++) preferences.add(category.getPreference(i));
        preferences.sort((a, b) -> Integer.compare(a.getOrder(), b.getOrder()));
        for (Preference preference : preferences) shown.add(preference.getKey());

        assertEquals(List.of(keys), shown);
    }
}
