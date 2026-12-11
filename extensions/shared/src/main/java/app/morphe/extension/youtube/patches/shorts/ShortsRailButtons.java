/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0.
 * Written by lavinhoque33, 2026-12-05.
 * Modified by lavinhoque33, 2026-12-10.
 */

package app.morphe.extension.youtube.patches.shorts;

import static app.morphe.extension.shared.utils.StringRef.str;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Function;

import app.morphe.extension.shared.utils.Logger;
import app.morphe.extension.shared.utils.ResourceUtils;
import app.morphe.extension.shared.utils.Utils;
import app.morphe.extension.youtube.patches.CommandRouterPatch;
import app.morphe.extension.youtube.patches.shortsicons.ShortsIconDrawable;
import app.morphe.extension.youtube.patches.shortsicons.ShortsIconDrawable.RailIcon;
import app.morphe.extension.youtube.patches.video.AdvancedVideoQualityMenuPatch;
import app.morphe.extension.youtube.settings.Settings;

/**
 * Buttons that this fork adds to the Shorts action buttons, above the Like button: Quality, Description,
 * Download and Clear screen, from the top. Each one has its own setting, and only the ones that are on are added.
 * <p>
 * Quality opens the quality menu, Description opens the description panel of the Short with the command router
 * of the app, Download starts the download of the Short with the downloader the user chose, and Clear screen
 * runs the command that the Clear screen row of the Shorts menu runs. Each one works on the Short that is open,
 * which is the one the app has selected in the pager of the Shorts, so a button of an earlier Short never acts on
 * the Short that is open now.
 * <p>
 * The app hides the controls, shows its own Restore screen button, and shows the controls again itself, so the
 * buttons hide while the app is in the clear mode. They are views of the overlay of the page, so they slide with
 * the page, and they follow the visibility and the alpha of the footer that holds the action buttons, such as
 * the fade while a Short is played at 2×. The buttons that do not fit above the footer, such as with the
 * comments open, are hidden, from the top.
 * <p>
 * Nothing is added while the settings are off. Main thread only.
 */
@SuppressWarnings("unused")
public final class ShortsRailButtons {
    /**
     * {@code Command} with the extension 2011, the {@code ReelContentClearModeCommand}, that holds
     * {@code state} (field 1) {@code ACTIVE} (2). The tag of the extension is the varint DA 7D, field 2011 with
     * the wire type 2 (length delimited).
     */
    static final byte[] CLEAR_MODE_COMMAND = {(byte) 0xDA, 0x7D, 0x02, 0x08, 0x02};

    /** The width of an action button of Shorts, and the height of the button. */
    private static final int BUTTON_WIDTH_DIP = 64;
    private static final int BUTTON_HEIGHT_DIP = 60;
    private static final int ICON_SIZE_DIP = 24;
    private static final int ICON_TOP_MARGIN_DIP = 8;
    private static final int LABEL_TOP_MARGIN_DIP = 4;
    private static final int LABEL_SIZE_SP = 12;
    private static final int LABEL_SHADOW_COLOR = 0x66000000;
    /** The progress bar and the icons above the Shorts player, which the buttons must not cover. */
    private static final int RESERVED_TOP_DIP = 112;

    /** If the clear mode of the app is active. It also hides the action buttons, that are Litho components. */
    private static volatile boolean clearModeActive;

    private ShortsRailButtons() {
    }

    /**
     * Injection point: the page is built, with the footer that holds the action buttons in its overlay container.
     */
    public static void install(FrameLayout overlay) {
        try {
            List<Action> actions = enabledActions();
            if (actions.isEmpty()) return;

            View container = overlay.findViewById(Ids.OVERLAY_CONTAINER);
            View footer = container instanceof FrameLayout ? container.findViewById(Ids.FOOTER) : null;
            // The buttons follow the footer in the same coordinates, as a sibling.
            if (footer == null || footer.getParent() != container) {
                Logger.printDebug(() -> "Shorts overlay has no footer container, buttons not added");
                return;
            }

            var layout = new FrameLayout.LayoutParams(
                    Utils.dipToPixels(BUTTON_WIDTH_DIP), Utils.dipToPixels(BUTTON_HEIGHT_DIP) * actions.size(),
                    Gravity.TOP | Gravity.END);
            ((FrameLayout) container).addView(new ButtonColumn(overlay.getContext(), footer, actions), layout);
        } catch (Exception ex) {
            Logger.printException(() -> "install failure", ex);
        }
    }

    /**
     * Injection point: the app writes the key that hides the action buttons in the clear mode.
     *
     * @param active If the clear mode is active.
     */
    public static void onClearModeChanged(boolean active) {
        clearModeActive = active;
    }

    private static List<Action> enabledActions() {
        List<Action> actions = new ArrayList<>(Action.values().length);
        for (Action action : Action.values()) {
            if (action.enabled.getAsBoolean()) actions.add(action);
        }
        return actions;
    }

    private static void runCommand(byte[] command, View sender, String name) {
        try {
            if (!CommandRouterPatch.executeCommand(command, new HashMap<>(), sender)) {
                Logger.printDebug(() -> "No shown activity to run the " + name + " command");
            }
        } catch (Exception ex) {
            Logger.printException(() -> name + " failure", ex);
        }
    }

    private static void clearScreen(View sender) {
        runCommand(CLEAR_MODE_COMMAND, sender, "clear mode");
    }

    private static void showDescription(View sender) {
        try {
            runCommand(ShortsDescriptionCommand.build(), sender, "description panel");
        } catch (IOException ex) {
            Logger.printException(() -> "Could not build the description panel command", ex);
        }
    }

    private static void openQualityMenu(View sender) {
        if (!AdvancedVideoQualityMenuPatch.openQualityMenuOfShort()) {
            Logger.printDebug(() -> "Quality menu was not opened");
        }
    }

    private static void downloadShort(View sender) {
        ShortsDownloadTarget.downloadActiveShort(null);
    }

    private static Drawable clearScreenIcon(Context context) {
        return context.getDrawable(ResourceUtils.getDrawableIdentifier("revanced_shorts_clear_screen_button_icon"));
    }

    /**
     * The buttons, from the top to the bottom.
     */
    private enum Action {
        QUALITY("revanced_shorts_quality_button_label", Settings.SHORTS_QUALITY_BUTTON::get,
                context -> ShortsIconDrawable.createRailIcon(context, RailIcon.QUALITY),
                ShortsRailButtons::openQualityMenu),
        DESCRIPTION("revanced_shorts_description_button_label", Settings.SHORTS_DESCRIPTION_BUTTON::get,
                context -> ShortsIconDrawable.createRailIcon(context, RailIcon.DESCRIPTION),
                ShortsRailButtons::showDescription),
        DOWNLOAD("revanced_shorts_download_button_label", Settings.SHORTS_DOWNLOAD_BUTTON::get,
                context -> ShortsIconDrawable.createRailIcon(context, RailIcon.DOWNLOAD),
                ShortsRailButtons::downloadShort),
        CLEAR_SCREEN("revanced_shorts_clear_screen_button_label", Settings.SHORTS_CLEAR_SCREEN_BUTTON::get,
                ShortsRailButtons::clearScreenIcon,
                ShortsRailButtons::clearScreen);

        final String labelKey;
        final BooleanSupplier enabled;
        final Function<Context, Drawable> icon;
        final Consumer<View> onClick;

        Action(String labelKey, BooleanSupplier enabled, Function<Context, Drawable> icon,
               Consumer<View> onClick) {
            this.labelKey = labelKey;
            this.enabled = enabled;
            this.icon = icon;
            this.onClick = onClick;
        }
    }

    private static final class Ids {
        static final int OVERLAY_CONTAINER = ResourceUtils.getIdIdentifier("reel_player_overlay_container");
        static final int FOOTER = ResourceUtils.getIdIdentifier("reel_player_footer_container");
    }

    /**
     * The stack of the buttons. It sits above the footer, so it needs no space in the footer.
     */
    @SuppressLint("ViewConstructor")
    private static final class ButtonColumn extends LinearLayout implements ViewTreeObserver.OnPreDrawListener {
        private final View footer;
        private final int buttonHeight = Utils.dipToPixels(BUTTON_HEIGHT_DIP);
        private final int reservedTop = Utils.dipToPixels(RESERVED_TOP_DIP);
        /** The number of buttons that are shown, from the bottom, or -1 before the first layout. */
        private int shownCount = -1;

        ButtonColumn(Context context, View footer, List<Action> actions) {
            super(context);
            this.footer = footer;

            setOrientation(VERTICAL);
            setVisibility(INVISIBLE);
            for (Action action : actions) {
                addView(new ButtonView(context, action), new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                        buttonHeight));
            }
        }

        @Override
        protected void onAttachedToWindow() {
            super.onAttachedToWindow();
            getViewTreeObserver().addOnPreDrawListener(this);
            sync();
        }

        @Override
        protected void onDetachedFromWindow() {
            ViewTreeObserver observer = getViewTreeObserver();
            if (observer.isAlive()) observer.removeOnPreDrawListener(this);
            super.onDetachedFromWindow();
        }

        /** Runs before each frame, as the footer is faded and moved without a layout of the page. */
        @Override
        public boolean onPreDraw() {
            sync();
            return true;
        }

        private void sync() {
            float alpha = footer.getAlpha();
            boolean show = ShortsRailLayout.shouldShow(
                    footer.getVisibility(), footer.getHeight(), alpha, clearModeActive);
            int footerTop = Math.round(footer.getTop() + footer.getTranslationY());
            int count = show
                    ? ShortsRailLayout.visibleCount(footerTop, buttonHeight, reservedTop, getChildCount())
                    : 0;

            int visibility = count > 0 ? VISIBLE : INVISIBLE;
            if (getVisibility() != visibility) setVisibility(visibility);
            if (count == 0) return;

            if (count != shownCount) showLast(count);
            setAlpha(alpha);
            // The column is placed at the top of the container, then moved to end right above the footer.
            setTranslationY(ShortsRailLayout.stackTop(footerTop, count * buttonHeight));
        }

        /** Shows the buttons from the bottom of the stack, and gives the column the height of the shown ones. */
        private void showLast(int count) {
            int firstShown = getChildCount() - count;
            for (int index = 0; index < getChildCount(); index++) {
                getChildAt(index).setVisibility(index >= firstShown ? VISIBLE : GONE);
            }

            getLayoutParams().height = count * buttonHeight;
            shownCount = count;
            requestLayout();
        }
    }

    /**
     * An icon and a label like the action buttons.
     */
    @SuppressLint("ViewConstructor")
    private static final class ButtonView extends LinearLayout {
        ButtonView(Context context, Action action) {
            super(context);

            String label = str(action.labelKey);
            setOrientation(VERTICAL);
            setGravity(Gravity.CENTER_HORIZONTAL);
            setClickable(true);
            setFocusable(true);
            setContentDescription(label);
            setOnClickListener(action.onClick::accept);

            var icon = new ImageView(context);
            icon.setImageDrawable(action.icon.apply(context));
            icon.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
            var iconLayout = new LayoutParams(Utils.dipToPixels(ICON_SIZE_DIP), Utils.dipToPixels(ICON_SIZE_DIP));
            iconLayout.topMargin = Utils.dipToPixels(ICON_TOP_MARGIN_DIP);
            addView(icon, iconLayout);

            var text = new TextView(context);
            text.setText(label);
            text.setTextColor(Color.WHITE);
            text.setTextSize(TypedValue.COMPLEX_UNIT_SP, LABEL_SIZE_SP);
            text.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
            text.setShadowLayer(Utils.dipToPixels(2), 0, Utils.dipToPixels(1), LABEL_SHADOW_COLOR);
            text.setSingleLine(true);
            text.setEllipsize(TextUtils.TruncateAt.END);
            text.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
            var textLayout = new LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            textLayout.topMargin = Utils.dipToPixels(LABEL_TOP_MARGIN_DIP);
            addView(text, textLayout);
        }
    }
}
