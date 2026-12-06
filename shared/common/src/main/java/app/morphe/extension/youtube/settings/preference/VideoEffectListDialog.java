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

import android.content.Context;

import app.morphe.extension.shared.ui.CustomListDialog;
import app.morphe.extension.youtube.patches.VideoEffectsPatch;
import app.morphe.extension.youtube.settings.VideoEffectsSettings;
import app.morphe.extension.youtube.settings.YouTubeSettingsStrings;
import app.reseam.runtime.Export;

/**
 * The Video effect row: a list of Off and the effects, which follows the effects the user changed.
 */
public final class VideoEffectListDialog {

    private VideoEffectListDialog() {
    }

    /**
     * @return The name of the selected effect, or Off.
     */
    @Export
    public static String summary() {
        String selected = VideoEffectsSettings.videoEffect.getValue();
        CharSequence[] values = VideoEffectsPatch.getEffectEntryValues();
        CharSequence[] entries = VideoEffectsPatch.getEffectEntries();
        for (int i = 0; i < values.length; i++) {
            if (selected.contentEquals(values[i])) return entries[i].toString();
        }
        return selected;
    }

    @Export
    public static void show(Context context) {
        CharSequence[] entries = VideoEffectsPatch.getEffectEntries();
        CharSequence[] values = VideoEffectsPatch.getEffectEntryValues();
        CustomListDialog.createListDialog(context, YouTubeSettingsStrings.INSTANCE.getVideoEffectDialog(),
                entries, values, VideoEffectsSettings.videoEffect.getValue(),
                index -> VideoEffectsSettings.videoEffect.setValue(values[index].toString())).show();
    }
}
