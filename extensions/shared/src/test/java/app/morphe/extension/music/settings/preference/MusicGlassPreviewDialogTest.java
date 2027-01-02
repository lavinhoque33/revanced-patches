/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0.
 * Modified by lavin33, 2026-12-04.
 * Written by lavin33, 2026-12-04.
 */

package app.morphe.extension.music.settings.preference;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.app.Application;
import android.app.Dialog;
import android.content.pm.PackageInfo;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;
import android.preference.Preference;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.SeekBar;
import android.widget.TextView;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowDialog;
import org.robolectric.util.ReflectionHelpers;

import java.util.ArrayList;
import java.util.List;

import app.morphe.extension.music.settings.Settings;
import app.morphe.extension.shared.ui.Dim;
import app.morphe.extension.shared.utils.StringRef;
import app.morphe.extension.shared.utils.Utils;

/** The glass style dialogs, whose last slider is the spacing, with the preview they draw. */
@RunWith(RobolectricTestRunner.class)
@Config(manifest = Config.NONE, sdk = 28)
@SuppressWarnings("deprecation")
public class MusicGlassPreviewDialogTest {
    private static final int PREVIEW_WIDTH = 1000;

    private Activity activity;

    @Before
    public void setUp() {
        installApp("9.50.51");
        activity = Robolectric.buildActivity(Activity.class).setup().get();
        Utils.setContext(activity);
        reset();
    }

    /**
     * The settings read the version of the app when their class is first used, which any test of the run may do.
     */
    private static void installApp(String version) {
        Application app = RuntimeEnvironment.getApplication();
        PackageInfo info = new PackageInfo();
        info.packageName = app.getPackageName();
        info.versionName = version;
        info.applicationInfo = app.getApplicationInfo();
        Shadows.shadowOf(app.getPackageManager()).installPackage(info);
        Utils.setContext(app);
    }

    @After
    public void reset() {
        Settings.NAVIGATION_BAR_GLASS.resetToDefault();
        Settings.MINIPLAYER_GLASS.resetToDefault();
        Settings.MINIPLAYER_GLASS_MERGE_NAVIGATION_BAR.resetToDefault();
        Settings.HIDE_NAVIGATION_BAR.resetToDefault();
        Settings.NAVIGATION_BAR_BOTTOM_SPACING.resetToDefault();
        Settings.NAVIGATION_BAR_MINIPLAYER_GAP.resetToDefault();
    }

    @Test
    public void bottomSpacingLiftsThePreviewedBarAndIsSavedOnlyByOk() {
        Dialog dialog = open(new MusicGlassNavigationBarPreference(activity, null));
        final int resting = barBottom(dialog);

        slide(dialog, 32);
        final float scale = PREVIEW_WIDTH / (float) activity.getResources().getDisplayMetrics().widthPixels;
        assertEquals(Dim.dp(32) * scale, resting - barBottom(dialog), 1f);
        assertEquals(0, (int) Settings.NAVIGATION_BAR_BOTTOM_SPACING.get());

        click(dialog, activity.getString(android.R.string.cancel));
        assertEquals(0, (int) Settings.NAVIGATION_BAR_BOTTOM_SPACING.get());

        dialog = open(new MusicGlassNavigationBarPreference(activity, null));
        slide(dialog, 32);
        click(dialog, activity.getString(android.R.string.ok));
        assertEquals(32, (int) Settings.NAVIGATION_BAR_BOTTOM_SPACING.get());

        dialog = open(new MusicGlassNavigationBarPreference(activity, null));
        final int lifted = barBottom(dialog);
        click(dialog, StringRef.str("revanced_settings_reset"));
        assertEquals(resting, barBottom(dialog));
        assertTrue(lifted < resting);
        assertEquals(32, (int) Settings.NAVIGATION_BAR_BOTTOM_SPACING.get());
        click(dialog, activity.getString(android.R.string.ok));
        assertEquals(0, (int) Settings.NAVIGATION_BAR_BOTTOM_SPACING.get());
    }

    @Test
    public void miniplayerGapLiftsThePreviewedCardAndIsSavedOnlyByOk() {
        Settings.MINIPLAYER_GLASS.save(true);
        Dialog dialog = open(new MusicGlassMiniplayerPreference(activity, null));
        final Rect resting = card(dialog);

        slide(dialog, 32);
        assertEquals(resting.bottom - Dim.dp(32), card(dialog).bottom);
        assertEquals(resting.height(), card(dialog).height());
        click(dialog, activity.getString(android.R.string.cancel));
        assertEquals(0, (int) Settings.NAVIGATION_BAR_MINIPLAYER_GAP.get());

        dialog = open(new MusicGlassMiniplayerPreference(activity, null));
        slide(dialog, 32);
        click(dialog, activity.getString(android.R.string.ok));
        assertEquals(32, (int) Settings.NAVIGATION_BAR_MINIPLAYER_GAP.get());

        dialog = open(new MusicGlassMiniplayerPreference(activity, null));
        click(dialog, StringRef.str("revanced_settings_reset"));
        assertEquals(resting, card(dialog));
        assertEquals(32, (int) Settings.NAVIGATION_BAR_MINIPLAYER_GAP.get());
    }

    @Test
    public void mergedGlassStaysAttachedWhateverTheGapAndSaysSo() {
        Settings.NAVIGATION_BAR_GLASS.save(true);
        Settings.MINIPLAYER_GLASS.save(true);
        Settings.MINIPLAYER_GLASS_MERGE_NAVIGATION_BAR.save(true);

        Dialog dialog = open(new MusicGlassMiniplayerPreference(activity, null));
        final Rect merged = card(dialog);
        slide(dialog, 32);

        assertEquals(merged, card(dialog));
        assertTrue(texts(dialog).contains(
                StringRef.str("morphe_music_navigation_bar_miniplayer_gap_merged_title")));
    }

    @Test
    public void importedMergeOnAVersionWithoutMergedGlassStillPreviewsTheGap() {
        installApp("9.15.51");
        Utils.setContext(activity);
        Settings.NAVIGATION_BAR_GLASS.save(true);
        Settings.MINIPLAYER_GLASS.save(true);
        Settings.MINIPLAYER_GLASS_MERGE_NAVIGATION_BAR.save(true);

        Dialog dialog = open(new MusicGlassMiniplayerPreference(activity, null));
        final Rect resting = card(dialog);
        slide(dialog, 32);

        assertEquals(resting.bottom - Dim.dp(32), card(dialog).bottom);
        assertTrue(texts(dialog).contains(StringRef.str("morphe_music_navigation_bar_miniplayer_gap_title")));
    }

    @Test
    public void hiddenNavigationBarLeavesNoGapToSet() {
        Settings.MINIPLAYER_GLASS.save(true);
        final int withBar = seekBars(open(new MusicGlassMiniplayerPreference(activity, null))).size();

        Settings.HIDE_NAVIGATION_BAR.save(true);
        assertEquals(withBar - 1, seekBars(open(new MusicGlassMiniplayerPreference(activity, null))).size());
    }

    private static Dialog open(Preference preference) {
        ReflectionHelpers.callInstanceMethod(preference, "onClick");
        return ShadowDialog.getLatestDialog();
    }

    /** Moves the slider of the spacing, the last one. Its values are the steps. */
    private static void slide(Dialog dialog, int value) {
        List<SeekBar> bars = seekBars(dialog);
        bars.get(bars.size() - 1).setProgress(value);
    }

    private static int barBottom(Dialog dialog) {
        View preview = draw(dialog);
        Rect capsule = ReflectionHelpers.getField(preview, "capsule");
        return capsule.bottom;
    }

    private static Rect card(Dialog dialog) {
        View preview = draw(dialog);
        Drawable glass = ReflectionHelpers.getField(preview, "glass");
        return new Rect(glass.getBounds());
    }

    /** Lays out and draws the preview, as the dialog does on screen. */
    private static View draw(Dialog dialog) {
        View preview = views(dialog).stream()
                .filter(view -> view.getClass().getSimpleName().equals("PreviewView"))
                .findFirst().orElseThrow(AssertionError::new);
        preview.measure(View.MeasureSpec.makeMeasureSpec(PREVIEW_WIDTH, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(Dim.dp(200), View.MeasureSpec.AT_MOST));
        final int height = preview.getMeasuredHeight();
        preview.layout(0, 0, PREVIEW_WIDTH, height);
        preview.draw(new Canvas(Bitmap.createBitmap(PREVIEW_WIDTH, height, Bitmap.Config.ARGB_8888)));
        return preview;
    }

    private static void click(Dialog dialog, String text) {
        views(dialog).stream()
                .filter(view -> view instanceof Button button && text.contentEquals(button.getText()))
                .findFirst().orElseThrow(AssertionError::new)
                .performClick();
    }

    private static List<SeekBar> seekBars(Dialog dialog) {
        List<SeekBar> bars = new ArrayList<>();
        for (View view : views(dialog)) {
            if (view instanceof SeekBar bar) bars.add(bar);
        }
        return bars;
    }

    private static List<String> texts(Dialog dialog) {
        List<String> texts = new ArrayList<>();
        for (View view : views(dialog)) {
            if (view instanceof TextView text) texts.add(text.getText().toString());
        }
        return texts;
    }

    private static List<View> views(Dialog dialog) {
        List<View> views = new ArrayList<>();
        views.add(dialog.getWindow().getDecorView());
        for (int i = 0; i < views.size(); i++) {
            if (views.get(i) instanceof ViewGroup group) {
                for (int child = 0; child < group.getChildCount(); child++) views.add(group.getChildAt(child));
            }
        }
        return views;
    }
}
