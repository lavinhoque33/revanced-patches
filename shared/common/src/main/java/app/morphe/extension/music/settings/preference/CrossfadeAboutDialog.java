/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches/pull/1065
 * https://github.com/MorpheApp/morphe-patches/pull/3635
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to this code.
 * Modified by lavinhoque33, 2026-12-04
 */

package app.morphe.extension.music.settings.preference;

import static android.view.ViewGroup.LayoutParams.MATCH_PARENT;
import static android.view.ViewGroup.LayoutParams.WRAP_CONTENT;

import android.content.Context;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;

import app.morphe.extension.music.settings.MusicSettingsStrings;
import app.morphe.extension.shared.ui.BrandUi;
import app.morphe.extension.shared.utils.ResourceUtils;
import app.reseam.runtime.Export;
import app.reseam.runtime.ui.ItemGroup;
import app.reseam.runtime.ui.Ui;

/**
 * What track crossfade does, where it works and who made it.
 */
public final class CrossfadeAboutDialog {
    private CrossfadeAboutDialog() {}

    @Export
    public static void show(Context context) {
        Ui ui = BrandUi.of(context);
        ItemGroup rows = ui.itemGroup();
        Context themed = rows.getContext();
        ImageView banner = new ImageView(themed);
        banner.setImageResource(ResourceUtils.getDrawableIdentifier("morphe_crossfade_about_banner"));
        banner.setAdjustViewBounds(true);
        banner.setScaleType(ImageView.ScaleType.FIT_CENTER);
        banner.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);

        MusicSettingsStrings strings = MusicSettingsStrings.INSTANCE;
        rows.add(ui.listItem(strings.getMorpheMusicCrossfadeAboutHowTitle())
                .supporting(strings.getMorpheMusicCrossfadeAboutHowSummary()));
        rows.add(ui.listItem(strings.getMorpheMusicCrossfadeAboutBestTitle())
                .supporting(strings.getMorpheMusicCrossfadeAboutBestSummary()));
        rows.add(ui.listItem(strings.getMorpheMusicCrossfadeAboutQuirksTitle())
                .supporting(strings.getMorpheMusicCrossfadeAboutQuirksSummary()));
        rows.add(ui.listItem(strings.getMorpheMusicCrossfadeAboutKnownTitle())
                .supporting(strings.getMorpheMusicCrossfadeAboutKnownSummary()));
        rows.add(ui.listItem(strings.getMorpheMusicCrossfadeAboutUnsupportedTitle())
                .supporting(strings.getMorpheMusicCrossfadeAboutUnsupportedSummary()));
        rows.add(ui.listItem(strings.getMorpheMusicCrossfadeAboutCreditTitle())
                .supporting(strings.getMorpheMusicCrossfadeAboutCreditSummary()));

        LinearLayout content = new LinearLayout(themed);
        content.setOrientation(LinearLayout.VERTICAL);
        content.addView(banner, MATCH_PARENT, WRAP_CONTENT);
        LinearLayout.LayoutParams rowsLayout = new LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT);
        rowsLayout.topMargin = ui.px(8f);
        content.addView(rows, rowsLayout);
        ScrollView scroll = new ScrollView(themed);
        scroll.addView(content, MATCH_PARENT, WRAP_CONTENT);
        ui.dialog().title(strings.getMorpheMusicCrossfadeAboutTitle())
                .view(scroll).dismissAction(themed.getText(android.R.string.ok)).show();
    }
}
