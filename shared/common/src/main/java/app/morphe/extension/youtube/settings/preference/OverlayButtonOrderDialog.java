/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0.
 * Modified by lavin33, 2026-12-04.
 * Written by lavinhoque33, 2026-12-10.
 */

package app.morphe.extension.youtube.settings.preference;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.app.Dialog;
import android.content.ClipData;
import android.content.ClipDescription;
import android.content.Context;
import android.graphics.PorterDuff;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.text.TextUtils;
import android.util.Pair;
import android.util.TypedValue;
import android.view.DragEvent;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AbsListView;
import android.widget.BaseAdapter;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.ArrayList;
import java.util.List;

import app.morphe.extension.shared.ui.CustomDialog;
import app.morphe.extension.shared.utils.BaseThemeUtils;
import app.morphe.extension.shared.utils.Logger;
import app.morphe.extension.shared.utils.ResourceUtils;
import app.morphe.extension.shared.utils.Utils;
import app.morphe.extension.youtube.patches.overlaybutton.OverlayButton;
import app.morphe.extension.youtube.patches.overlaybutton.OverlayButtonOrder;
import app.morphe.extension.youtube.patches.overlaybutton.OverlayButtonsLayout;
import app.morphe.extension.youtube.settings.FeedVideoActionsSettings;
import app.morphe.extension.youtube.settings.YouTubeSettingsStrings;
import app.reseam.runtime.Export;

/**
 * Lets the user arrange the buttons of the bottom player overlay by dragging them.
 * <p>
 * The order is saved when the dialog's OK button is pressed, and the controls that are showing are arranged
 * at once. Only the buttons this build has are listed. A button that is turned off by its own setting is
 * listed too, so the order stays complete when the button is turned on.
 */
@SuppressWarnings({"unused", "deprecation"})
public final class OverlayButtonOrderDialog {

    /** The height of one row of the list. */
    private static final int ROW_HEIGHT_DIP = 48;

    /** The most the list takes of the dialog, which scrolls when there are more rows. */
    private static final int MAX_LIST_HEIGHT_DIP = 440;

    private static final int ICON_SIZE_DIP = 24;

    /** The band at the top and bottom edge of the list in which a dragged row scrolls it. */
    private static final int EDGE_SCROLL_BAND_DIP = 36;

    /** The most the list scrolls in one frame while a row is dragged, so it never runs away from the finger. */
    private static final int EDGE_SCROLL_MAX_STEP_DIP = 8;

    /** The label the quality button draws as its icon. */
    private static final String QUALITY_ICON_LABEL = "HD";

    private OverlayButtonOrderDialog() {
    }

    /** The saved order of the buttons this build has, which is also shown after an import. */
    @Export
    public static String summary() {
        StringBuilder summary = new StringBuilder();
        for (OverlayButton button : OverlayButtonOrder.editorOrder(
                FeedVideoActionsSettings.overlayButtonsOrder.getValue(), getBuildButtons())) {
            if (summary.length() > 0) summary.append(" → ");
            summary.append(getLabel(button));
        }
        return summary.toString();
    }

    /** @return The buttons this build has in the bottom controls layout, in their default order. */
    static List<OverlayButton> getBuildButtons() {
        List<OverlayButton> buttons = new ArrayList<>();
        for (OverlayButton button : OverlayButton.defaultOrder()) {
            if (ResourceUtils.getIdIdentifier(button.getViewIdName()) != 0) {
                buttons.add(button);
            }
        }
        return buttons;
    }

    @Export
    public static void show(Activity context) {
        PendingOrder pendingOrder = new PendingOrder(getBuildButtons());
        OverlayButtonAdapter adapter = new OverlayButtonAdapter(context, pendingOrder.buttons);

        Pair<Dialog, LinearLayout> dialogPair = CustomDialog.create(
                context,
                YouTubeSettingsStrings.INSTANCE.getOverlayButtonsOrderDialog(),
                null,
                null,
                null,
                () -> {
                    if (pendingOrder.save()) OverlayButtonsLayout.refreshButtonOrder();
                },
                null,
                YouTubeSettingsStrings.INSTANCE.getRevancedSettingsReset(),
                () -> {
                    pendingOrder.reset();
                    adapter.notifyDataSetChanged();
                },
                false
        );

        LinearLayout mainLayout = dialogPair.second;
        mainLayout.addView(createContent(context, adapter, pendingOrder.buttons.size()),
                mainLayout.getChildCount() - 1,
                new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT));
        dialogPair.first.show();
    }

    private static LinearLayout createContent(Context context, OverlayButtonAdapter adapter, int rowCount) {
        LinearLayout content = new LinearLayout(context);
        content.setOrientation(LinearLayout.VERTICAL);

        TextView instructions = new TextView(context);
        instructions.setText(YouTubeSettingsStrings.INSTANCE.getRevancedOverlayButtonsOrderInstructions());
        instructions.setTextColor(BaseThemeUtils.getAppForegroundColor());
        instructions.setPadding(Utils.dipToPixels(8), 0, Utils.dipToPixels(8), Utils.dipToPixels(12));
        content.addView(instructions);

        content.addView(getListView(context, adapter), new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                Utils.dipToPixels(Math.min(ROW_HEIGHT_DIP * rowCount, MAX_LIST_HEIGHT_DIP))));
        return content;
    }

    @NonNull
    private static ListView getListView(Context context, OverlayButtonAdapter adapter) {
        ListView listView = new ListView(context);
        listView.setAdapter(adapter);
        // A divider would add to the row height that the slot under a dragged finger is computed from.
        listView.setDivider(null);
        listView.setDividerHeight(0);

        DragScroller scroller = new DragScroller(listView, adapter);
        listView.setOnDragListener((view, event) -> {
            switch (event.getAction()) {
                case DragEvent.ACTION_DRAG_STARTED:
                    return event.getClipDescription() != null
                            && event.getClipDescription().hasMimeType(ClipDescription.MIMETYPE_TEXT_PLAIN);
                case DragEvent.ACTION_DRAG_LOCATION:
                    if (event.getLocalState() instanceof OverlayButton button) {
                        scroller.onDragLocation(button, event.getY());
                    }
                    return true;
                case DragEvent.ACTION_DRAG_ENDED:
                case DragEvent.ACTION_DROP:
                    scroller.stop();
                    return true;
                default:
                    return true;
            }
        });
        return listView;
    }

    /**
     * Moves the dragged row to the slot under the finger and scrolls the list at its edges.
     * <p>
     * The slot is computed from the content coordinates of the finger, so a list that scrolls under a still
     * finger keeps the finger on the slot it is on. The row moves by changing the adapter only: the list is
     * never told to scroll to the row, which would move the viewport under the finger on every move.
     */
    private static final class DragScroller implements Runnable {
        private final ListView listView;
        private final OverlayButtonAdapter adapter;
        private final int rowHeight = Utils.dipToPixels(ROW_HEIGHT_DIP);
        private final int bandSize = Utils.dipToPixels(EDGE_SCROLL_BAND_DIP);
        private final int maxStep = Utils.dipToPixels(EDGE_SCROLL_MAX_STEP_DIP);

        @Nullable
        private OverlayButton dragged;
        private float lastY;
        private boolean scrolling;

        DragScroller(ListView listView, OverlayButtonAdapter adapter) {
            this.listView = listView;
            this.adapter = adapter;
        }

        void onDragLocation(OverlayButton button, float viewY) {
            dragged = button;
            lastY = viewY;

            moveToSlotUnderFinger();
            if (!scrolling && edgeStep() != 0) {
                scrolling = true;
                listView.postOnAnimation(this);
            }
        }

        void stop() {
            dragged = null;
            scrolling = false;
            listView.removeCallbacks(this);
        }

        // One frame of the edge scroll. A finger that rests in the band sends no events, so this repeats itself.
        @Override
        public void run() {
            int step = edgeStep();
            if (dragged == null || step == 0) {
                scrolling = false;
                return;
            }

            listView.scrollListBy(step);
            moveToSlotUnderFinger();
            listView.postOnAnimation(this);
        }

        private int edgeStep() {
            return OverlayButtonDragMath.edgeScrollStep(lastY, listView.getHeight(), bandSize, maxStep);
        }

        private void moveToSlotUnderFinger() {
            View first = listView.getChildAt(0);
            if (dragged == null || first == null) return;

            int offset = OverlayButtonDragMath.scrollOffset(
                    listView.getFirstVisiblePosition(), first.getTop(), rowHeight);
            int slot = OverlayButtonDragMath.slotAt(lastY, offset, rowHeight, adapter.getCount());
            adapter.moveButton(dragged, slot);
        }
    }

    /** Stages edits until OK. Saving the default order stores nothing, so the overlay is as the layout has it. */
    static final class PendingOrder {
        private final List<OverlayButton> defaultOrder;
        final List<OverlayButton> buttons;

        PendingOrder(List<OverlayButton> defaultOrder) {
            this.defaultOrder = List.copyOf(defaultOrder);
            this.buttons = OverlayButtonOrder.editorOrder(
                    FeedVideoActionsSettings.overlayButtonsOrder.getValue(), defaultOrder);
        }

        void reset() {
            buttons.clear();
            buttons.addAll(defaultOrder);
        }

        /** @return If the saved order changed. */
        boolean save() {
            String serialized = OverlayButtonOrder.serialize(buttons, defaultOrder);
            boolean changed = !serialized.equals(FeedVideoActionsSettings.overlayButtonsOrder.getValue());
            FeedVideoActionsSettings.overlayButtonsOrder.setValue(serialized);
            return changed;
        }
    }

    static String getLabel(OverlayButton button) {
        YouTubeSettingsStrings strings = YouTubeSettingsStrings.INSTANCE;
        return switch (button) {
            case GEMINI -> strings.getRevancedOverlayButtonsOrderItemGemini();
            case VOT -> strings.getRevancedOverlayButtonsOrderItemVot();
            case GOOGLE_VOT -> strings.getRevancedOverlayButtonsOrderItemGoogleVot();
            case SPEED_DIALOG -> strings.getRevancedOverlayButtonsOrderItemSpeedDialog();
            case VIDEO_QUALITY -> strings.getRevancedOverlayButtonsOrderItemVideoQuality();
            case COPY_VIDEO_URL -> strings.getRevancedOverlayButtonsOrderItemCopyVideoUrl();
            case COPY_VIDEO_URL_TIMESTAMP -> strings.getRevancedOverlayButtonsOrderItemCopyVideoUrlTimestamp();
            case GHOST_PLAY -> strings.getRevancedOverlayButtonsOrderItemGhostPlay();
            case LOOP_SEGMENT -> strings.getRevancedOverlayButtonsOrderItemLoopSegment();
            case MUTE_VOLUME -> strings.getRevancedOverlayButtonsOrderItemMuteVolume();
            case WHITELIST -> strings.getRevancedOverlayButtonsOrderItemWhitelist();
            case PLAY_ALL -> strings.getRevancedOverlayButtonsOrderItemPlayAll();
            case ALWAYS_REPEAT -> strings.getRevancedOverlayButtonsOrderItemAlwaysRepeat();
            case EXTERNAL_DOWNLOAD -> strings.getRevancedOverlayButtonsOrderItemExternalDownload();
            case FULLSCREEN_VIDEO_SCALE -> strings.getRevancedOverlayButtonsOrderItemFullscreenVideoScale();
            case FULLSCREEN_VIDEO_ALIGNMENT -> strings.getRevancedOverlayButtonsOrderItemFullscreenVideoAlignment();
        };
    }

    private static final class OverlayButtonAdapter extends BaseAdapter {
        private final Context context;
        private final List<OverlayButton> buttons;
        private final int foregroundColor;

        private OverlayButtonAdapter(Context context, List<OverlayButton> buttons) {
            this.context = context;
            this.buttons = buttons;
            this.foregroundColor = BaseThemeUtils.getAppForegroundColor();
        }

        @Override
        public int getCount() {
            return buttons.size();
        }

        @Override
        public OverlayButton getItem(int position) {
            return buttons.get(position);
        }

        @Override
        public long getItemId(int position) {
            return getItem(position).ordinal();
        }

        @NonNull
        @Override
        public View getView(int position, View convertView, @NonNull ViewGroup parent) {
            OverlayButton button = getItem(position);
            LinearLayout row = new LinearLayout(context);
            row.setGravity(Gravity.CENTER_VERTICAL);
            // Every row has the same height, which the slot under a dragged finger is computed from.
            row.setLayoutParams(new AbsListView.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, Utils.dipToPixels(ROW_HEIGHT_DIP)));
            row.setPadding(Utils.dipToPixels(8), 0, Utils.dipToPixels(8), 0);

            LinearLayout.LayoutParams iconParams = new LinearLayout.LayoutParams(
                    Utils.dipToPixels(ICON_SIZE_DIP), Utils.dipToPixels(ICON_SIZE_DIP));
            iconParams.setMarginEnd(Utils.dipToPixels(16));
            row.addView(createIcon(button), iconParams);

            TextView label = new TextView(context);
            label.setText(getLabel(button));
            label.setTextColor(foregroundColor);
            label.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
            label.setSingleLine();
            label.setEllipsize(TextUtils.TruncateAt.END);
            row.addView(label, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1.0f));

            row.addView(createHandle(button), new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.MATCH_PARENT));
            return row;
        }

        @SuppressLint({"ClickableViewAccessibility", "SetTextI18n"})
        private TextView createHandle(OverlayButton button) {
            TextView handle = new TextView(context);
            handle.setText("═");
            handle.setTextColor(foregroundColor);
            handle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 24);
            handle.setGravity(Gravity.CENTER);
            handle.setMinWidth(Utils.dipToPixels(ROW_HEIGHT_DIP));
            handle.setContentDescription(String.format(
                    YouTubeSettingsStrings.INSTANCE.getRevancedOverlayButtonsOrderDragHandle(), getLabel(button)));
            handle.setOnTouchListener((view, event) -> {
                if (event.getAction() == MotionEvent.ACTION_DOWN) {
                    // The list and the dialog must not take the gesture over from the drag.
                    view.getParent().requestDisallowInterceptTouchEvent(true);
                    ClipData clipData = ClipData.newPlainText("overlay_button", button.getKey());
                    View.DragShadowBuilder shadowBuilder = new View.DragShadowBuilder(view);
                    view.startDragAndDrop(clipData, shadowBuilder, button, 0);
                }
                return true;
            });
            return handle;
        }

        /** The icon of the button in the color of the dialog text, since the icons are white for the player. */
        @SuppressLint("SetTextI18n")
        private View createIcon(OverlayButton button) {
            Drawable drawable = loadIcon(button.getIconName());
            if (drawable == null) {
                TextView text = new TextView(context);
                text.setText(button == OverlayButton.VIDEO_QUALITY ? QUALITY_ICON_LABEL : "");
                text.setTextColor(foregroundColor);
                text.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
                text.setTypeface(Typeface.DEFAULT_BOLD);
                text.setGravity(Gravity.CENTER);
                return text;
            }

            ImageView image = new ImageView(context);
            image.setImageDrawable(drawable);
            image.setScaleType(ImageView.ScaleType.FIT_CENTER);
            image.setColorFilter(foregroundColor, PorterDuff.Mode.SRC_IN);
            return image;
        }

        @Nullable
        private Drawable loadIcon(@Nullable String iconName) {
            if (iconName == null) return null;

            int id = ResourceUtils.getDrawableIdentifier(iconName);
            if (id == 0) return null;

            try {
                Drawable drawable = context.getDrawable(id);
                return drawable == null ? null : drawable.mutate();
            } catch (Exception ex) {
                Logger.printDebug(() -> "Could not load overlay button icon: " + iconName, ex);
                return null;
            }
        }

        private void moveButton(OverlayButton button, int targetPosition) {
            int currentPosition = buttons.indexOf(button);
            if (currentPosition < 0 || currentPosition == targetPosition
                    || targetPosition < 0 || targetPosition >= buttons.size()) {
                return;
            }

            buttons.remove(currentPosition);
            buttons.add(targetPosition, button);
            notifyDataSetChanged();
        }
    }
}
