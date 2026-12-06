/*
 * Copyright 2026 Morphe.
 * Copyright (C) 2026 lavinhoque33
 * https://github.com/MorpheApp/morphe-patches/pull/5137
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to this code.
 * Licensed under the GNU General Public License v3.0.
 * Modified by lavinhoque33, 2026-12-05.
 */

package app.morphe.extension.youtube.settings.preference;

import android.app.Dialog;
import android.content.Context;
import android.util.Pair;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.annotation.Nullable;

import java.util.List;

import app.morphe.extension.shared.ui.CustomDialog;
import app.morphe.extension.shared.ui.Dim;
import app.morphe.extension.shared.utils.BaseThemeUtils;
import app.morphe.extension.shared.utils.Logger;
import app.morphe.extension.shared.utils.ResourceUtils;
import app.morphe.extension.youtube.patches.VideoEffectsPatch;
import app.morphe.extension.youtube.patches.VideoEffectsPatch.CustomEffect;
import app.morphe.extension.youtube.settings.YouTubeSettingsStrings;
import app.reseam.runtime.Export;

/**
 * Lists the custom video effects to change or delete them, and adds new effects.
 */
public final class VideoEffectCustomEffectsDialog {

    private VideoEffectCustomEffectsDialog() {
    }

    private static YouTubeSettingsStrings strings() {
        return YouTubeSettingsStrings.INSTANCE;
    }

    @Export
    public static void show(Context context) {
        try {
            Pair<Dialog, LinearLayout> dialogPair = CustomDialog.create(
                    context,
                    strings().getVideoEffectsCustomEditor(),
                    null,
                    null,
                    strings().getMorpheVideoEffectsCustomClose(),
                    () -> { },
                    null,
                    strings().getMorpheVideoEffectsCustomAdd(),
                    () -> showEditDialog(context, null),
                    true,
                    true
            );
            Dialog dialog = dialogPair.first;
            LinearLayout mainLayout = dialogPair.second;

            LinearLayout rows = new LinearLayout(context);
            rows.setOrientation(LinearLayout.VERTICAL);
            ScrollView scrollView = new ScrollView(context);
            scrollView.setVerticalScrollBarEnabled(false);
            scrollView.addView(rows);
            addEffectRows(context, dialog, rows);

            // Before the dialog buttons, which are the last view.
            mainLayout.addView(scrollView, mainLayout.getChildCount() - 1,
                    new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1.0f));

            if (VideoEffectEditor.isDefaultEffectMissing()) {
                Button restore = CustomDialog.createButton(context, dialog,
                        strings().getMorpheVideoEffectsCustomRestore(),
                        () -> restoreDefaultEffects(context), false, true);
                LinearLayout.LayoutParams restoreParams = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, Dim.dp36);
                restoreParams.setMargins(0, Dim.dp8, 0, 0);
                mainLayout.addView(restore, mainLayout.getChildCount() - 1, restoreParams);
            }

            dialog.show();
        } catch (Exception ex) {
            Logger.printException(() -> "show failure", ex);
        }
    }

    private static void addEffectRows(Context context, Dialog dialog, LinearLayout rows) {
        rows.removeAllViews();

        List<CustomEffect> effects = VideoEffectsPatch.getCustomEffects();
        if (effects.isEmpty()) {
            TextView empty = new TextView(context);
            empty.setText(strings().getMorpheVideoEffectsCustomEmpty());
            empty.setTextSize(16);
            empty.setTextColor(BaseThemeUtils.getAppForegroundColor());
            rows.addView(empty);
            return;
        }

        for (CustomEffect effect : effects) {
            LinearLayout row = new LinearLayout(context);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setOnClickListener(v -> {
                dialog.dismiss();
                showEditDialog(context, effect);
            });

            TextView name = new TextView(context);
            name.setText(effect.name);
            name.setTextSize(16);
            name.setTextColor(BaseThemeUtils.getAppForegroundColor());
            name.setPadding(0, Dim.dp12, Dim.dp8, Dim.dp12);
            row.addView(name, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f));

            ImageView delete = new ImageView(context);
            delete.setImageResource(ResourceUtils.getDrawableIdentifier("morphe_ic_video_effect_delete"));
            delete.setColorFilter(BaseThemeUtils.getAppForegroundColor());
            delete.setContentDescription(strings().getMorpheVideoEffectsCustomDelete());
            delete.setPadding(Dim.dp8, Dim.dp8, Dim.dp8, Dim.dp8);
            delete.setOnClickListener(v -> confirmDelete(context, effect.name,
                    () -> addEffectRows(context, dialog, rows)));
            row.addView(delete, new LinearLayout.LayoutParams(Dim.dp40, Dim.dp40));

            rows.addView(row);
        }
    }

    private static void restoreDefaultEffects(Context context) {
        try {
            VideoEffectEditor.restoreDefaultEffects();
            show(context);
        } catch (Exception ex) {
            Logger.printException(() -> "restoreDefaultEffects failure", ex);
        }
    }

    private static void confirmDelete(Context context, String name, Runnable onDeleted) {
        CustomDialog.create(
                context,
                strings().getMorpheVideoEffectsCustomDeleteTitle(),
                String.format(strings().getMorpheVideoEffectsCustomDeleteMessage(), name),
                null,
                strings().getMorpheVideoEffectsCustomDelete(),
                () -> {
                    try {
                        VideoEffectEditor.deleteEffect(name);
                        onDeleted.run();
                    } catch (Exception ex) {
                        Logger.printException(() -> "Could not delete custom video effect", ex);
                    }
                },
                () -> { },
                null,
                null,
                true
        ).first.show();
    }

    /**
     * @param effect The effect to change, or null to add a new effect.
     */
    private static void showEditDialog(Context context, @Nullable CustomEffect effect) {
        VideoEffectEditor.show(context, effect, () -> show(context));
    }
}
