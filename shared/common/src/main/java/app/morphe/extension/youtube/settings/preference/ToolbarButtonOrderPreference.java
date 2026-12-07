/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0.
 * Modified by lavinhoque33, 2026-12-04.
 * Written by lavinhoque33, 2026-11-29.
 */

package app.morphe.extension.youtube.settings.preference;

import app.morphe.extension.youtube.settings.GeneralOverrideButtonsSettings;
import app.morphe.extension.youtube.settings.GhostSettings;
import app.morphe.extension.youtube.settings.GeneralToolbarSettings;

import android.annotation.SuppressLint;
import android.app.Activity;
import app.reseam.runtime.Export;
import app.morphe.extension.youtube.settings.YouTubeSettingsStrings;
import android.app.Dialog;
import android.content.ClipData;
import android.content.ClipDescription;
import android.content.Context;
import android.util.Pair;
import android.util.TypedValue;
import android.view.DragEvent;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.BaseAdapter;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;

import androidx.annotation.NonNull;

import java.util.ArrayList;
import java.util.List;

import app.morphe.extension.shared.ui.CustomDialog;
import app.morphe.extension.shared.utils.BaseThemeUtils;
import app.morphe.extension.shared.utils.Utils;
import app.morphe.extension.youtube.patches.general.DownloadActionsPatch;
import app.morphe.extension.youtube.patches.general.ToolbarButton;
import app.morphe.extension.youtube.patches.general.ToolbarButtonOrder;
import app.morphe.extension.youtube.patches.general.ToolbarButtonOrderPatch;
import app.morphe.extension.youtube.patches.ghostplay.GhostPlayPatch;

/**
 * Lets the user arrange the buttons of the top toolbar, including the buttons RVX adds, by dragging them.
 * <p>
 * The order is saved when the dialog's OK button is pressed, and the toolbars are laid out again at once.
 * A button that is hidden by its own setting is listed too, dimmed, so the order stays complete
 * when the button is shown again.
 */
@SuppressWarnings({"unused", "deprecation"})
public final class ToolbarButtonOrderPreference {
    private static final int ROW_HEIGHT_DIP = 48;

    private ToolbarButtonOrderPreference() {
    }

    /** Updates the summary after an import or a change made by another preference instance. */
    @Export
    public static String summary() {
        StringBuilder summary = new StringBuilder();
        for (ToolbarButton button : ToolbarButtonOrder.editorOrder(GeneralToolbarSettings.toolbarButtonOrder.getValue())) {
            if (isHidden(button)) continue;

            if (summary.length() > 0) summary.append(" → ");
            summary.append(getLabel(button));
        }
        return summary.toString();
    }

    @Export
    public static void show(Activity context) {
        PendingOrder pendingOrder = new PendingOrder();
        ToolbarButtonAdapter adapter = new ToolbarButtonAdapter(context, pendingOrder.buttons);

        ListView listView = getListView(context, adapter);

        LinearLayout content = new LinearLayout(context);
        content.setOrientation(LinearLayout.VERTICAL);
        TextView instructions = new TextView(context);
        instructions.setText(YouTubeSettingsStrings.INSTANCE.getRevancedToolbarButtonOrderInstructions());
        instructions.setTextColor(BaseThemeUtils.getAppForegroundColor());
        instructions.setPadding(Utils.dipToPixels(8), 0, Utils.dipToPixels(8), Utils.dipToPixels(12));
        content.addView(instructions);
        content.addView(listView, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                Utils.dipToPixels(ROW_HEIGHT_DIP * pendingOrder.buttons.size())));

        Pair<Dialog, LinearLayout> dialogPair = CustomDialog.create(
                context,
                YouTubeSettingsStrings.INSTANCE.getToolbarButtonOrder(),
                null,
                null,
                null,
                () -> {
                    if (pendingOrder.save()) ToolbarButtonOrderPatch.refreshToolbars();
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
        mainLayout.addView(content, mainLayout.getChildCount() - 1,
                new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT));
        dialogPair.first.show();
    }

    @NonNull
    private static ListView getListView(Context context, ToolbarButtonAdapter adapter) {
        ListView listView = new ListView(context);
        listView.setAdapter(adapter);
        listView.setOnDragListener((view, event) -> {
            switch (event.getAction()) {
                case DragEvent.ACTION_DRAG_STARTED:
                    return event.getClipDescription() != null
                            && event.getClipDescription().hasMimeType(ClipDescription.MIMETYPE_TEXT_PLAIN);
                case DragEvent.ACTION_DRAG_LOCATION:
                    Object state = event.getLocalState();
                    int targetPosition = listView.pointToPosition(0, (int) event.getY());
                    if (state instanceof ToolbarButton button
                            && targetPosition != AdapterView.INVALID_POSITION) {
                        adapter.moveButton(button, targetPosition, listView);
                    }
                    return true;
                default:
                    return true;
            }
        });
        return listView;
    }

    /** Stages edits until OK. Saving the default order removes the setting, so the toolbar is stock again. */
    static final class PendingOrder {
        final List<ToolbarButton> buttons = new ArrayList<>(
                ToolbarButtonOrder.editorOrder(GeneralToolbarSettings.toolbarButtonOrder.getValue()));

        void reset() {
            buttons.clear();
            buttons.addAll(ToolbarButton.defaultOrder());
        }

        /** @return If the saved order changed. */
        boolean save() {
            String serialized = buttons.equals(ToolbarButton.defaultOrder())
                    ? "" : ToolbarButtonOrder.serialize(buttons);
            boolean changed = !serialized.equals(GeneralToolbarSettings.toolbarButtonOrder.getValue());
            GeneralToolbarSettings.toolbarButtonOrder.setValue(serialized);
            return changed;
        }
    }

    /**
     * @return If the setting of the button stops it from being shown. The Settings shortcut is never hidden
     * here, because YouTube's own gear on the You tab is a toolbar button that this order also moves.
     */
    static boolean isHidden(ToolbarButton button) {
        return switch (button) {
            case CAST -> GeneralToolbarSettings.hideToolbarCastButton.getValue();
            case MESSAGES -> GeneralToolbarSettings.hideToolbarMessagesButton.getValue();
            case CREATE -> GeneralToolbarSettings.hideToolbarCreateButton.getValue();
            case NOTIFICATIONS -> GeneralToolbarSettings.hideToolbarNotificationButton.getValue();
            case GHOST -> !(GhostPlayPatch.isEnabled() && GhostSettings.ghostPlayToolbarButton.getValue());
            case SEARCH -> GeneralToolbarSettings.hideToolbarSearchButton.getValue();
            case SETTINGS -> false;
            case DOWNLOADS -> !DownloadActionsPatch.isBuiltInDownloaderEnabled()
                    || !GeneralOverrideButtonsSettings.showOfflineLibraryButton.getValue();
        };
    }

    static String getLabel(ToolbarButton button) {
        return switch (button) {
            case CAST -> YouTubeSettingsStrings.INSTANCE.getRevancedToolbarButtonOrderCast();
            case MESSAGES -> YouTubeSettingsStrings.INSTANCE.getRevancedToolbarButtonOrderMessages();
            case CREATE -> YouTubeSettingsStrings.INSTANCE.getRevancedToolbarButtonOrderCreate();
            case NOTIFICATIONS -> YouTubeSettingsStrings.INSTANCE.getRevancedToolbarButtonOrderNotifications();
            case GHOST -> YouTubeSettingsStrings.INSTANCE.getRevancedToolbarButtonOrderGhost();
            case SEARCH -> YouTubeSettingsStrings.INSTANCE.getRevancedToolbarButtonOrderSearch();
            case SETTINGS -> YouTubeSettingsStrings.INSTANCE.getRevancedToolbarButtonOrderSettings();
            case DOWNLOADS -> YouTubeSettingsStrings.INSTANCE.getRevancedToolbarButtonOrderDownloads();
        };
    }

    private static final class ToolbarButtonAdapter extends BaseAdapter {
        private final Context context;
        private final List<ToolbarButton> buttons;
        private final int foregroundColor;

        private ToolbarButtonAdapter(Context context, List<ToolbarButton> buttons) {
            this.context = context;
            this.buttons = buttons;
            this.foregroundColor = BaseThemeUtils.getAppForegroundColor();
        }

        @Override
        public int getCount() {
            return buttons.size();
        }

        @Override
        public ToolbarButton getItem(int position) {
            return buttons.get(position);
        }

        @Override
        public long getItemId(int position) {
            return getItem(position).ordinal();
        }

        @SuppressLint({"ClickableViewAccessibility", "SetTextI18n"})
        @NonNull
        @Override
        public View getView(int position, View convertView, @NonNull ViewGroup parent) {
            ToolbarButton button = getItem(position);
            boolean hidden = isHidden(button);
            LinearLayout row = new LinearLayout(context);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setMinimumHeight(Utils.dipToPixels(ROW_HEIGHT_DIP));
            row.setPadding(Utils.dipToPixels(8), 0, Utils.dipToPixels(8), 0);

            TextView label = new TextView(context);
            String name = getLabel(button);
            label.setText(hidden ? String.format(YouTubeSettingsStrings.INSTANCE.getRevancedToolbarButtonOrderHidden(), name) : name);
            label.setAlpha(hidden ? 0.45f : 1.0f);
            label.setTextColor(foregroundColor);
            label.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
            row.addView(label, new LinearLayout.LayoutParams(
                    0, LinearLayout.LayoutParams.WRAP_CONTENT, 1.0f));

            TextView handle = new TextView(context);
            handle.setText("═");
            handle.setTextColor(foregroundColor);
            handle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 24);
            handle.setGravity(Gravity.CENTER);
            handle.setMinWidth(Utils.dipToPixels(ROW_HEIGHT_DIP));
            handle.setContentDescription(String.format(YouTubeSettingsStrings.INSTANCE.getRevancedToolbarButtonOrderDragHandle(), name));
            handle.setOnTouchListener((view, event) -> {
                if (event.getAction() == MotionEvent.ACTION_DOWN) {
                    ClipData clipData = ClipData.newPlainText("toolbar_button", button.getId());
                    View.DragShadowBuilder shadowBuilder = new View.DragShadowBuilder(view);
                    view.startDragAndDrop(clipData, shadowBuilder, button, 0);
                }
                return true;
            });
            row.addView(handle, new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.MATCH_PARENT));
            return row;
        }

        private void moveButton(ToolbarButton button, int targetPosition, ListView listView) {
            int currentPosition = buttons.indexOf(button);
            if (currentPosition < 0 || currentPosition == targetPosition
                    || targetPosition < 0 || targetPosition >= buttons.size()) {
                return;
            }

            buttons.remove(currentPosition);
            buttons.add(targetPosition, button);
            notifyDataSetChanged();
            listView.setSelection(targetPosition);
        }
    }
}
