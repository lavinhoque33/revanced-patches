/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to this code.
 * Licensed under the GNU General Public License v3.0.
 * Modified by lavin33, 2026-12-04.
 */

package app.morphe.extension.music.settings;

import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;

import app.morphe.extension.shared.ui.Dim;
import app.reseam.runtime.Export;

/**
 * The RVX rows of the bold icon styles, whose icons keep the air of their 48 dp box: the label follows the glyph
 * at the gap of YouTube's settings rather than the list's own gap after the icon view.
 */
public final class MusicIconRows {

    private MusicIconRows() {
    }

    /** Injection point, after the row got its icon. Rows without a shown icon keep their spacing. */
    @Export
    public static void setIconMarginEnd(LinearLayout row, int marginEndDp) {
        if (!(row.getChildAt(0) instanceof ImageView image) || image.getVisibility() != View.VISIBLE) return;
        if (!(image.getLayoutParams() instanceof ViewGroup.MarginLayoutParams params)) return;

        final int marginEnd = Dim.dp(marginEndDp);
        if (params.getMarginEnd() == marginEnd) return;

        params.setMarginEnd(marginEnd);
        image.setLayoutParams(params);
    }
}
