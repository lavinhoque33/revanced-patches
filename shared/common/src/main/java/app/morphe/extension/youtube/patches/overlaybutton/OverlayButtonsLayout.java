/*
 * Copyright (C) 2026 lavinhoque33
 *
 * This file is part of the revanced-patches project:
 * https://github.com/anddea/revanced-patches
 *
 * Licensed under the GNU General Public License v3.0.
 * Written by lavinhoque33, 2026-11-30.
 * Modified by lavinhoque33, 2026-12-04.
 * Modified by lavin33, 2026-12-04.
 *
 * ------------------------------------------------------------------------
 * GPLv3 Section 7 – Additional Terms & Attribution Requirements
 * ------------------------------------------------------------------------
 *
 * This file contains substantial original work by the author(s) listed above.
 *
 * In accordance with Section 7 of the GNU General Public License v3.0,
 * the following additional terms apply to this file:
 *
 * 1. Source Credit Preservation (Section 7(b)): This specific copyright notice
 *    and the list of original authors above must be preserved in any copy
 *    or derivative work. You may add your own copyright notice below it,
 *    but you may not remove the original one.
 *
 * 2. Origin & Modification Marking (Section 7(c)): Modified versions must be
 *    clearly marked as such (e.g., by adding a "Modified by" line or a new
 *    copyright notice) and must not be misrepresented as the original work.
 *
 * 3. Version Control Attribution (Section 7(b)): Any ports or substantial
 *    modifications must retain historical authorship credit in version control
 *    systems (e.g., Git), listing original author(s) appropriately and
 *    modifiers as committers or co-authors.
 *
 * 4. User Interface Attribution (Section 7(b)): Any works containing or
 *    derived from this material must maintain a visible credit or
 *    acknowledgment to the original author(s) within the application's
 *    user interface (e.g., in an "About" or "Credits" section).
 */

package app.morphe.extension.youtube.patches.overlaybutton;

import android.content.res.Resources;
import android.util.DisplayMetrics;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.function.Function;

import app.morphe.extension.shared.settings.SettingValues;
import app.morphe.extension.shared.utils.Logger;
import app.morphe.extension.shared.utils.ResourceUtils;
import app.morphe.extension.shared.utils.Utils;
import app.morphe.extension.youtube.patches.general.ToolbarButtonOrder;
import app.morphe.extension.youtube.settings.FeedVideoActionsSettings;
import app.reseam.runtime.Export;

/**
 * Sizes the overlay buttons and the space below them for the selected settings, and arranges the buttons
 * in the saved order.
 * <p>
 * The layouts of the patch are the default ones, so a setting that is left alone changes nothing.
 */
@SuppressWarnings("unused")
public final class OverlayButtonsLayout {

    public enum BottomMargin {
        DEFAULT(2.5f),
        MINIMUM(0.1f),
        WIDER(5.0f);

        final float dip;

        BottomMargin(float dip) {
            this.dip = dip;
        }
    }

    private static final float WIDER_BUTTON_DIP = 56;

    // The timestamps and the chapter title sit closer to the time bar than the app has them, unless the buttons
    // have more space between them.
    private static final float TIMESTAMPS_BOTTOM_PADDING_DIP = 14;
    private static final float CHAPTER_TITLE_BOTTOM_PADDING_DIP = 16;

    // The tag the patch gives the row of buttons of the legacy bottom controls, the other layout has another one.
    private static final String LEGACY_ROW_TAG = "morphe_legacy_overlay";

    private static final String ROW_ID = "revanced_overlay_buttons_scroll_view";
    private static final String BOTTOM_MARGIN_ID = "revanced_overlay_buttons_bottom_margin";
    private static final String TIMESTAMPS_ID = "timestamps_container";
    private static final String CHAPTER_TITLE_ID = "time_bar_chapter_title";

    // The native fullscreen button and the stub it is inflated from, which only the legacy controls resize.
    private static final String FULLSCREEN_BUTTON_ID = "fullscreen_button";
    private static final String FULLSCREEN_BUTTON_STUB_ID = "youtube_controls_fullscreen_button_stub";

    /**
     * Every bottom controls view that was inflated. YouTube can inflate more than one, and the one that shows
     * a video need not be the last one, so all of them are arranged again when the order changes.
     */
    private static final Set<View> inflatedControls = Collections.newSetFromMap(new WeakHashMap<>());

    /** If the order was changed while the app runs, so the controls that show are checked against it. */
    private static boolean orderChangedWhileRunning = false;

    private OverlayButtonsLayout() {
    }

    /**
     * Injection point.
     */
    @Export
    public static void initializeButton(View controlsView) {
        try {
            applyLayout(controlsView);
        } catch (Exception ex) {
            Logger.printException(() -> "initializeButton failure", ex);
        }
    }

    /**
     * Injection point.
     */
    @Export
    public static void setVisibilityNegatedImmediate() {
    }

    /**
     * Injection point.
     */
    @Export
    public static void setVisibilityImmediate(boolean visible) {
        if (visible && orderChangedWhileRunning) arrangeInflatedControls();
    }

    /**
     * Injection point.
     */
    @Export
    public static void setVisibility(boolean visible, boolean animated) {
        if (visible && orderChangedWhileRunning) arrangeInflatedControls();
    }

    /**
     * Arranges the buttons of every bottom controls view after the saved order changed, and again each time
     * the controls show, which leaves a row that is in order alone. Controls inflated later are arranged then.
     */
    public static void refreshButtonOrder() {
        orderChangedWhileRunning = true;
        arrangeInflatedControls();
        Logger.printDebug(() -> "Overlay button order changed, arranged controls: " + inflatedControls.size());
    }

    private static void arrangeInflatedControls() {
        try {
            for (View controlsView : inflatedControls) {
                arrangeButtons(findView(controlsView, ROW_ID), true);
            }
        } catch (Exception ex) {
            Logger.printException(() -> "arrangeInflatedControls failure", ex);
        }
    }

    private static void applyLayout(View controlsView) {
        boolean widerSpace = FeedVideoActionsSettings.overlayButtonsWiderSpace.getValue();

        View row = findView(controlsView, ROW_ID);
        inflatedControls.add(controlsView);
        arrangeButtons(row, false);

        boolean legacyControls = row != null && LEGACY_ROW_TAG.equals(row.getTag());
        if (legacyControls) {
            applyBottomMargin(controlsView);
            applyLegacyControls(controlsView, row, widerSpace);
        }

        if (widerSpace && controlsView instanceof ViewGroup controls) {
            widenButtons(controls, legacyControls);
        }
    }

    /**
     * @param row           The scrolling row of the buttons, or null for controls without it.
     * @param restoreLayout If the buttons are put back in the order of the layout when no order is saved,
     *                      which is needed once the buttons of showing controls were arranged.
     */
    private static void arrangeButtons(@Nullable View row, boolean restoreLayout) {
        if (!(row instanceof ViewGroup scroll) || !(scroll.getChildAt(0) instanceof ViewGroup buttons)) return;

        String savedOrder = FeedVideoActionsSettings.overlayButtonsOrder.getValue();
        if (savedOrder.isEmpty() && !restoreLayout) return;

        Resources resources = row.getResources();
        if (arrangeButtons(buttons, view -> getIdName(resources, view), savedOrder)) {
            Logger.printDebug(() -> "Arranged the overlay buttons in the order: " + savedOrder);
        }
    }

    /**
     * Puts the buttons of a row in the saved order. A button and its placeholder move together, and a view
     * that is not one of the buttons keeps its place, so the order is only ever applied to the buttons.
     * <p>
     * A button that is hidden stays hidden, because only the positions change. Arranging a row again changes
     * nothing, and a row that is already in order is left alone.
     *
     * @param idNameOf The name of the id of a view, or null for a view without one.
     * @return If the row was changed.
     */
    static boolean arrangeButtons(ViewGroup buttons, Function<View, String> idNameOf, String savedOrder) {
        List<List<View>> units = groupButtons(buttons, idNameOf);

        List<OverlayButton> defaultOrder = presentButtons(units, idNameOf);
        List<OverlayButton> order = OverlayButtonOrder.editorOrder(savedOrder, defaultOrder);

        List<List<View>> arranged = ToolbarButtonOrder.arrangeByRank(units, unit -> {
            OverlayButton button = OverlayButton.fromViewIdName(idNameOf.apply(unit.get(0)));
            return button == null ? null : order.indexOf(button);
        });
        if (arranged.equals(units)) return false;

        buttons.removeAllViews();
        for (List<View> unit : arranged) {
            for (View view : unit) {
                buttons.addView(view);
            }
        }
        return true;
    }

    // A button followed by its placeholder is one unit. Anything else is a unit of its own.
    private static List<List<View>> groupButtons(ViewGroup buttons, Function<View, String> idNameOf) {
        List<List<View>> units = new ArrayList<>();

        for (int i = 0; i < buttons.getChildCount(); i++) {
            View child = buttons.getChildAt(i);
            List<View> unit = new ArrayList<>(2);
            unit.add(child);

            OverlayButton button = OverlayButton.fromViewIdName(idNameOf.apply(child));
            if (button != null && i + 1 < buttons.getChildCount()) {
                View next = buttons.getChildAt(i + 1);
                if (button.getPlaceholderIdName().equals(idNameOf.apply(next))) {
                    unit.add(next);
                    i++;
                }
            }
            units.add(unit);
        }
        return units;
    }

    // The buttons the row has, in their default order.
    private static List<OverlayButton> presentButtons(List<List<View>> units, Function<View, String> idNameOf) {
        List<OverlayButton> present = new ArrayList<>();
        for (List<View> unit : units) {
            OverlayButton button = OverlayButton.fromViewIdName(idNameOf.apply(unit.get(0)));
            if (button != null) present.add(button);
        }

        List<OverlayButton> defaultOrder = new ArrayList<>(OverlayButton.defaultOrder());
        defaultOrder.retainAll(present);
        return defaultOrder;
    }

    // The buttons of the modern controls are beside the fullscreen button, and the space below the legacy ones
    // is the view that this sizes, so the modern controls keep the default one.
    private static void applyBottomMargin(View controlsView) {
        View bottomMargin = findView(controlsView, BOTTOM_MARGIN_ID);
        if (bottomMargin != null) {
            BottomMargin margin = SettingValues.enumValue(FeedVideoActionsSettings.overlayButtonsMargin,
                    BottomMargin.class);
            setHeight(bottomMargin, margin.dip);
        }
    }

    private static void applyLegacyControls(View controlsView, View row, boolean widerSpace) {
        if (widerSpace) {
            setHeight(row, WIDER_BUTTON_DIP);
            return;
        }

        setBottomPadding(findView(controlsView, CHAPTER_TITLE_ID), CHAPTER_TITLE_BOTTOM_PADDING_DIP);
        setBottomPadding(findView(controlsView, TIMESTAMPS_ID), TIMESTAMPS_BOTTOM_PADDING_DIP);
    }

    private static void widenButtons(ViewGroup parent, boolean legacyControls) {
        Resources resources = parent.getResources();

        for (int i = 0; i < parent.getChildCount(); i++) {
            View child = parent.getChildAt(i);

            String name = getIdName(resources, child);
            if (name != null && isWidenedButton(name, child, legacyControls)) {
                ViewGroup.LayoutParams params = child.getLayoutParams();
                params.width = dimensionPixelSize(WIDER_BUTTON_DIP);
                params.height = dimensionPixelSize(WIDER_BUTTON_DIP);
                child.setLayoutParams(params);
            }

            if (child instanceof ViewGroup group) {
                widenButtons(group, legacyControls);
            }
        }
    }

    private static boolean isWidenedButton(String name, View view, boolean legacyControls) {
        // A placeholder takes the place of a button while it fades out.
        if (name.endsWith("_placeholder")) return true;

        boolean isNativeFullscreenButton = name.equals(FULLSCREEN_BUTTON_ID) || name.equals(FULLSCREEN_BUTTON_STUB_ID);
        boolean isButton = isNativeFullscreenButton
                ? legacyControls
                : name.endsWith("_button") && !name.equals("multiview_button");
        if (!isButton) return false;

        // A size of 0 lets the constraints decide, which the buttons that fill their space need.
        ViewGroup.LayoutParams params = view.getLayoutParams();
        return params != null && params.width != 0 && params.height != 0;
    }

    @Nullable
    private static String getIdName(Resources resources, View view) {
        int id = view.getId();
        if (id == View.NO_ID) return null;

        try {
            return resources.getResourceEntryName(id);
        } catch (Resources.NotFoundException ex) {
            // An id that is not in the resources, one that was made for the view.
            return null;
        }
    }

    @Nullable
    private static View findView(View parent, String idName) {
        int id = ResourceUtils.getIdIdentifier(idName);
        return id == 0 ? null : parent.findViewById(id);
    }

    private static void setHeight(View view, float dip) {
        ViewGroup.LayoutParams params = view.getLayoutParams();
        params.height = dimensionPixelSize(dip);
        view.setLayoutParams(params);
    }

    private static void setBottomPadding(@Nullable View view, float dip) {
        if (view == null) return;

        view.setPadding(view.getPaddingLeft(), view.getPaddingTop(), view.getPaddingRight(),
                dimensionPixelSize(dip));
    }

    /**
     * The size a layout gets for a dimension, rounded and never 0 unless the dimension is.
     */
    private static int dimensionPixelSize(float dip) {
        DisplayMetrics metrics = Utils.getResources().getDisplayMetrics();
        int pixels = Math.round(dip * metrics.density);
        if (pixels != 0 || dip == 0) return pixels;

        return dip > 0 ? 1 : -1;
    }
}
