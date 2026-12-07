/*
 * Copyright 2026 Morphe.
 * Copyright (C) 2026 lavinhoque33
 * Modified by lavinhoque33, 2026-11-10.
 * Modified by lavinhoque33, 2026-12-04.
 * https://github.com/MorpheApp/morphe-patches
 *
 * Original hard forked code:
 * https://github.com/ReVanced/revanced-patches/commit/724e6d61b2ecd868c1a9a37d465a688e83a74799
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to Morphe contributions.
 */

package app.morphe.extension.shared.settings.preference;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.app.Dialog;
import android.content.Context;
import android.content.res.TypedArray;
import android.graphics.Color;
import android.graphics.drawable.ShapeDrawable;
import android.net.Uri;
import android.text.InputType;
import android.text.TextUtils;
import android.util.Pair;
import android.util.SparseBooleanArray;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.view.inputmethod.InputMethodManager;
import android.widget.BaseAdapter;
import android.widget.Button;
import android.widget.Checkable;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;

import androidx.annotation.Nullable;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.function.IntFunction;

import app.morphe.extension.shared.patches.EnableDebuggingPatch;
import app.morphe.extension.shared.settings.BaseAppSettings;
import app.morphe.extension.shared.settings.SharedSettingsStrings;
import app.morphe.extension.shared.settings.YouTubeSharedSettings;
import app.morphe.extension.shared.ui.CustomDialog;
import app.morphe.extension.shared.ui.Dim;
import app.morphe.extension.shared.ui.RestartDialog;
import app.morphe.extension.shared.utils.BaseThemeUtils;
import app.morphe.extension.shared.utils.Logger;
import app.morphe.extension.shared.utils.PackageUtils;
import app.morphe.extension.shared.utils.ResourceUtils;
import app.morphe.extension.shared.utils.TextFileExport;
import app.morphe.extension.shared.utils.Utils;
import app.morphe.extension.youtube.settings.YouTubeSettingsStrings;
import app.reseam.runtime.Export;
import app.reseam.runtime.Reseam;

/**
 * The dialog for managing feature flags, opened from the settings.
 * Flags can be blocked, forced on, exported and imported, and the flag that causes
 * an app behavior can be found with a binary search.
 */
@SuppressWarnings("unused")
public final class FeatureFlagsManagerDialog {

    /**
     * Flags to hide from the UI.
     */
    private static final Set<Long> FLAGS_TO_IGNORE = Set.of(
            45386834L, // 'You' tab settings icon.
            // Cairo. Blocking it with all other flags mixes old and new settings.
            45532100L
    );

    /**
     * What the app does with a flag.
     */
    private enum FlagState {
        /** The app decides. */
        AUTO,
        /** Always off. */
        BLOCKED,
        /** Always on. */
        FORCED
    }

    /**
     * Which flags the list shows.
     */
    private enum FlagFilter {
        ACTIVE(count -> YouTubeSettingsStrings.INSTANCE.morpheDebugFeatureFlagsManagerFilterActive(
                String.valueOf(count))),
        INACTIVE(count -> YouTubeSettingsStrings.INSTANCE.morpheDebugFeatureFlagsManagerFilterInactive(
                String.valueOf(count))),
        BLOCKED(count -> YouTubeSettingsStrings.INSTANCE.morpheDebugFeatureFlagsManagerFilterBlocked(
                String.valueOf(count))),
        FORCED(count -> YouTubeSettingsStrings.INSTANCE.morpheDebugFeatureFlagsManagerFilterForced(
                String.valueOf(count)));

        /** The chip text, given the number of flags the filter shows. */
        final IntFunction<String> chipText;

        FlagFilter(IntFunction<String> chipText) {
            this.chipText = chipText;
        }

        boolean matches(FlagState state, @Nullable Boolean loggedValue) {
            return switch (this) {
                case ACTIVE -> state == FlagState.AUTO && Boolean.TRUE.equals(loggedValue);
                case INACTIVE -> state == FlagState.AUTO && !Boolean.TRUE.equals(loggedValue);
                case BLOCKED -> state == FlagState.BLOCKED;
                case FORCED -> state == FlagState.FORCED;
            };
        }
    }

    /**
     * Tracks state for range selection in ListView.
     */
    private static class ListViewSelectionState {
        int lastClickedPosition = -1; // Position of the last clicked item.
        boolean isRangeSelecting = false; // True while a range is being selected.
    }

    private final Activity activity;

    /**
     * All flags shown in the dialog and what the app does with each of them.
     */
    private final TreeMap<Long, FlagState> flagStates = new TreeMap<>();

    /**
     * The last logged state of each flag.
     */
    private final Map<Long, Boolean> loggedFlagStates = new HashMap<>();

    private final Map<FlagFilter, TextView> chips = new LinkedHashMap<>();

    private FlagFilter filter = FlagFilter.ACTIVE;

    private FlagAdapter adapter;

    private ListView listView;

    private EditText searchBox;

    private LinearLayout actionButtons;

    private LinearLayout selectionButtons;

    private ImageButton deselectButton;

    private FeatureFlagsManagerDialog(Activity activity) {
        this.activity = activity;
    }

    @Export
    public static void show(Activity activity) {
        try {
            new FeatureFlagsManagerDialog(activity).showFlagsManagerDialog();
        } catch (Exception ex) {
            Logger.printException(() -> "show failure", ex);
        }
    }

    /**
     * Shows the main dialog for managing feature flags.
     */
    private void showFlagsManagerDialog() {
        if (!BaseAppSettings.debug.getValue()) {
            Utils.showToastShort(SharedSettingsStrings.INSTANCE.getRevancedDebugLogsDisabled());
            return;
        }

        Context context = activity;

        // A search in progress replaces the manager until it is finished or canceled.
        FeatureFlagsBisect bisect = FeatureFlagsBisect.isActive() ? FeatureFlagsBisect.load() : null;
        if (bisect != null) {
            showBisectDialog(context, bisect);
            return;
        }

        if (!loadFlagStates()) {
            // It's impossible to reach the settings menu without reaching at least one flag.
            // So if there's no flags, then that means the user has just enabled debugging
            // but has not restarted the app yet.
            Utils.showToastShort(YouTubeSettingsStrings.INSTANCE.getMorpheDebugFeatureFlagsManagerToastNoFlags());
            return;
        }

        filter = FlagFilter.ACTIVE;
        chips.clear();

        Pair<Dialog, LinearLayout> dialogPair = CustomDialog.create(
                context,
                YouTubeSettingsStrings.INSTANCE.getDebugFeatureFlagsManager(),
                null,
                null,
                YouTubeSettingsStrings.INSTANCE.getMorpheSettingsSave(),
                this::saveFlags,
                () -> {},
                YouTubeSettingsStrings.INSTANCE.getRevancedSettingsReset(),
                this::resetFlags,
                true
        );

        Dialog dialog = dialogPair.first;
        LinearLayout mainLayout = dialogPair.second;
        LinearLayout.LayoutParams contentParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1.0f);

        // Insert content before the dialog button row.
        View contentView = createContentView(context, dialog);
        mainLayout.addView(contentView, mainLayout.getChildCount() - 1, contentParams);

        dialog.show();

        Window window = dialog.getWindow();
        if (window != null) {
            WindowManager.LayoutParams params = window.getAttributes();
            params.height = WindowManager.LayoutParams.MATCH_PARENT;
            window.setAttributes(params);

            // Keep the buttons reachable while the keyboard is open, and do not
            // open the keyboard until the search box is tapped.
            window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_HIDDEN
                    | WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        }
    }

    /**
     * Loads the state of every flag from the app log and the saved settings.
     *
     * @return True if at least one flag was detected by the app.
     */
    private boolean loadFlagStates() {
        Map<Long, Boolean> loggedFlags = EnableDebuggingPatch.getAllLoggedFlags();
        loggedFlagStates.clear();
        loggedFlagStates.putAll(loggedFlags);

        Set<Long> blockedFlags = EnableDebuggingPatch.parseFlags(
                YouTubeSharedSettings.disabledFeatureFlags.getValue());
        Set<Long> forcedFlags = EnableDebuggingPatch.parseFlags(
                YouTubeSharedSettings.forcedFeatureFlags.getValue());

        flagStates.clear();
        // 1. Add logged flags.
        for (Long flag : loggedFlags.keySet()) {
            if (FLAGS_TO_IGNORE.contains(flag)) continue;
            flagStates.put(flag, blockedFlags.contains(flag)
                    ? FlagState.BLOCKED
                    : forcedFlags.contains(flag)
                    ? FlagState.FORCED
                    : FlagState.AUTO);
        }

        // 2. Add overrides that haven't been logged yet.
        // This ensures they stay in the list so the user can see/remove them.
        for (Long flag : blockedFlags) {
            if (FLAGS_TO_IGNORE.contains(flag)) continue;
            flagStates.putIfAbsent(flag, FlagState.BLOCKED);
        }
        for (Long flag : forcedFlags) {
            if (FLAGS_TO_IGNORE.contains(flag)) continue;
            flagStates.putIfAbsent(flag, FlagState.FORCED);
        }

        return !loggedFlags.isEmpty();
    }

    /**
     * Creates the dialog content: search box, filter chips, flag list and the bottom buttons.
     */
    private View createContentView(Context context, Dialog dialog) {
        LinearLayout contentLayout = new LinearLayout(context);
        contentLayout.setOrientation(LinearLayout.VERTICAL);

        adapter = new FlagAdapter(context);
        listView = createListView(context);

        searchBox = createSearchBox(context);
        contentLayout.addView(searchBox);
        contentLayout.addView(createFilterChips(context));
        contentLayout.addView(listView, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        contentLayout.addView(createBottomBar(context, dialog));

        adapter.refresh();
        updateChips();
        updateBottomBar();

        // Take the initial focus so the search box does not open the keyboard.
        contentLayout.setFocusableInTouchMode(true);
        contentLayout.requestFocus();

        return contentLayout;
    }

    /**
     * Creates the search box that filters the list.
     */
    @SuppressLint("ClickableViewAccessibility")
    private EditText createSearchBox(Context context) {
        EditText search = CustomDialog.createSearchBar(context,
                YouTubeSettingsStrings.INSTANCE.getMorpheDebugFeatureFlagsManagerSearchHint(), query -> {
            adapter.searchQuery = query == null ? "" : query.trim();
            adapter.refresh();
            listView.clearChoices();
            updateChips();
            updateBottomBar();
        });

        search.setInputType(InputType.TYPE_CLASS_NUMBER);

        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.setMargins(0, 0, 0, Dim.dp8);
        search.setLayoutParams(params);

        return search;
    }

    private View createFilterChips(Context context) {
        LinearLayout row = new LinearLayout(context);
        row.setOrientation(LinearLayout.HORIZONTAL);

        for (FlagFilter flagFilter : FlagFilter.values()) {
            TextView chip = createChip(context, flagFilter);
            chips.put(flagFilter, chip);
            row.addView(chip);
        }

        // Chips can be wider than the dialog once the counts are translated.
        HorizontalScrollView scrollView = new HorizontalScrollView(context);
        scrollView.setHorizontalScrollBarEnabled(false);
        scrollView.setOverScrollMode(View.OVER_SCROLL_NEVER);
        // Fade the chip that is cut off, otherwise nothing shows the row can be scrolled.
        scrollView.setHorizontalFadingEdgeEnabled(true);
        scrollView.setFadingEdgeLength(Dim.dp24);
        scrollView.addView(row);

        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.setMargins(0, 0, 0, Dim.dp8);
        scrollView.setLayoutParams(params);

        return scrollView;
    }

    private TextView createChip(Context context, FlagFilter chipFilter) {
        TextView chip = new TextView(context);
        chip.setTextSize(13);
        chip.setSingleLine(true);
        chip.setGravity(Gravity.CENTER);
        chip.setPadding(Dim.dp12, Dim.dp6, Dim.dp12, Dim.dp6);
        chip.setOnClickListener(v -> {
            filter = chipFilter;
            listView.clearChoices();
            adapter.refresh();
            updateChips();
            updateBottomBar();
        });

        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.setMargins(0, 0, Dim.dp8, 0);
        chip.setLayoutParams(params);

        return chip;
    }

    /**
     * Updates the chip text and highlights the selected chip.
     */
    private void updateChips() {
        for (Map.Entry<FlagFilter, TextView> entry : chips.entrySet()) {
            FlagFilter chipFilter = entry.getKey();
            TextView chip = entry.getValue();

            int flagCount = 0;
            for (Map.Entry<Long, FlagState> flagEntry : flagStates.entrySet()) {
                if (chipFilter.matches(flagEntry.getValue(), loggedFlagStates.get(flagEntry.getKey()))) flagCount++;
            }

            final boolean selected = chipFilter == filter;
            chip.setText(chipFilter.chipText.apply(flagCount));
            chip.setTextColor(selected
                    ? (BaseThemeUtils.isDarkModeEnabled() ? Color.BLACK : Color.WHITE)
                    : BaseThemeUtils.getAppForegroundColor());

            chip.setBackground(CustomDialog.createRoundedBackground(16, selected
                    ? BaseThemeUtils.getOkButtonBackgroundColor()
                    : BaseThemeUtils.getEditTextBackground()));
        }
    }

    /**
     * Creates the flag list with multi-select and range selection.
     */
    @SuppressLint("ClickableViewAccessibility")
    private ListView createListView(Context context) {
        ListView list = new ListView(context);
        list.setChoiceMode(ListView.CHOICE_MODE_MULTIPLE);
        list.setDividerHeight(0);
        list.setAdapter(adapter);
        list.setPadding(0, Dim.dp4, 0, Dim.dp4);
        list.setOverScrollMode(View.OVER_SCROLL_NEVER);
        list.setBackground(CustomDialog.createRoundedBackground(10, BaseThemeUtils.getEditTextBackground()));

        final ListViewSelectionState state = new ListViewSelectionState();

        list.setOnItemClickListener((parent, view, position, id) -> {
            if (!state.isRangeSelecting) {
                state.lastClickedPosition = position;
            } else {
                state.isRangeSelecting = false;
            }
            updateBottomBar();
        });

        list.setOnItemLongClickListener((parent, view, position, id) -> {
            if (state.lastClickedPosition == -1) {
                list.setItemChecked(position, true);
                state.lastClickedPosition = position;
            } else {
                int start = Math.min(state.lastClickedPosition, position);
                int end = Math.max(state.lastClickedPosition, position);
                for (int i = start; i <= end; i++) {
                    list.setItemChecked(i, true);
                }
                state.isRangeSelecting = true;
            }
            updateBottomBar();
            return true;
        });

        list.setOnTouchListener((view, event) -> {
            if (event.getAction() == MotionEvent.ACTION_DOWN) {
                hideKeyboard(view);
            }
            if (event.getAction() == MotionEvent.ACTION_UP && state.isRangeSelecting) {
                state.isRangeSelecting = false;
            }
            return false;
        });

        return list;
    }

    private void hideKeyboard(View view) {
        InputMethodManager manager = (InputMethodManager)
                view.getContext().getSystemService(Context.INPUT_METHOD_SERVICE);
        if (manager != null) {
            manager.hideSoftInputFromWindow(view.getWindowToken(), 0);
        }
        if (searchBox != null) {
            searchBox.clearFocus();
        }
    }

    /**
     * Creates the bottom bar, which shows the state buttons while flags are selected
     * and the global actions otherwise.
     */
    private View createBottomBar(Context context, Dialog dialog) {
        LinearLayout bar = new LinearLayout(context);
        bar.setOrientation(LinearLayout.VERTICAL);

        actionButtons = new LinearLayout(context);
        actionButtons.setOrientation(LinearLayout.HORIZONTAL);
        actionButtons.setGravity(Gravity.CENTER);
        actionButtons.addView(createIconButton(context, "morphe_settings_select_all", () -> {
            for (int i = 0, count = adapter.getCount(); i < count; i++) {
                listView.setItemChecked(i, true);
            }
            updateBottomBar();
        }));
        actionButtons.addView(createIconButton(context, "morphe_settings_copy_all", this::copyFlags));
        actionButtons.addView(createIconButton(context, "morphe_settings_import_export",
                () -> showImportExportDialog(context)));
        actionButtons.addView(createIconButton(context, "morphe_settings_bisect",
                () -> showBisectStartDialog(context, dialog)));

        selectionButtons = new LinearLayout(context);
        selectionButtons.setOrientation(LinearLayout.HORIZONTAL);
        selectionButtons.setGravity(Gravity.CENTER);

        deselectButton = createIconButton(context, "morphe_settings_deselect_all", () -> {
            listView.clearChoices();
            adapter.notifyDataSetChanged();
            updateBottomBar();
        });

        bar.addView(actionButtons);
        bar.addView(selectionButtons);

        return bar;
    }

    /**
     * Shows the state buttons only while flags are selected.
     */
    private void updateBottomBar() {
        final boolean hasSelection = !getSelectedFlags().isEmpty();
        actionButtons.setVisibility(hasSelection ? View.GONE : View.VISIBLE);
        selectionButtons.setVisibility(hasSelection ? View.VISIBLE : View.GONE);

        if (hasSelection) {
            selectionButtons.removeAllViews();
            Context context = activity;

            Button actionButton = switch (filter) {
                case ACTIVE -> createStateButton(context,
                        YouTubeSettingsStrings.INSTANCE.getMorpheDebugFeatureFlagsManagerActionForceOff(),
                        FlagState.BLOCKED);
                case INACTIVE -> createStateButton(context,
                        YouTubeSettingsStrings.INSTANCE.getMorpheDebugFeatureFlagsManagerActionForceOn(),
                        FlagState.FORCED);
                case BLOCKED, FORCED -> createStateButton(context,
                        YouTubeSettingsStrings.INSTANCE.getMorpheDebugFeatureFlagsManagerActionRemove(),
                        FlagState.AUTO);
            };

            selectionButtons.addView(actionButton);
            selectionButtons.addView(deselectButton);
        }
    }

    /**
     * Creates a button that applies a state to the selected flags.
     */
    private Button createStateButton(Context context, String text, FlagState state) {
        Button button = CustomDialog.createButton(context, null, text,
                () -> applyStateToSelection(state), false, false);

        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0, Dim.dp36, 1f);
        params.setMargins(Dim.dp4, Dim.dp8, Dim.dp4, Dim.dp8);
        button.setLayoutParams(params);

        return button;
    }

    /**
     * Creates a styled ImageButton.
     */
    @SuppressLint("ResourceType")
    private ImageButton createIconButton(Context context, String drawableName, Runnable action) {
        ImageButton button = new ImageButton(context);

        button.setImageResource(ResourceUtils.getDrawableIdentifier(drawableName));
        button.setScaleType(ImageView.ScaleType.CENTER);
        int[] attrs = {android.R.attr.selectableItemBackgroundBorderless};
        //noinspection Recycle
        TypedArray ripple = context.obtainStyledAttributes(attrs);
        button.setBackgroundDrawable(ripple.getDrawable(0));
        ripple.recycle();

        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(Dim.dp32, Dim.dp32);
        params.setMargins(Dim.dp8, Dim.dp8, Dim.dp8, Dim.dp8);
        button.setLayoutParams(params);

        button.setOnClickListener(v -> action.run());

        return button;
    }

    /**
     * @return The selected flags, or an empty list if nothing is selected.
     */
    private List<Long> getSelectedFlags() {
        List<Long> selected = new ArrayList<>();
        if (listView == null) return selected;

        SparseBooleanArray checked = listView.getCheckedItemPositions();
        for (int i = 0, count = adapter.getCount(); i < count; i++) {
            if (checked.get(i)) {
                selected.add(adapter.getItem(i));
            }
        }

        return selected;
    }

    private void applyStateToSelection(FlagState state) {
        for (Long flag : getSelectedFlags()) {
            flagStates.put(flag, state);
        }

        listView.clearChoices();
        adapter.refresh();
        updateChips();
        updateBottomBar();
    }

    /**
     * Copies the selected flags, or all shown flags if nothing is selected.
     */
    private void copyFlags() {
        List<Long> flags = getSelectedFlags();
        if (flags.isEmpty()) {
            for (int i = 0, count = adapter.getCount(); i < count; i++) {
                flags.add(adapter.getItem(i));
            }
        }

        Utils.setClipboard(EnableDebuggingPatch.serializeFlags(flags));
        Utils.showToastShort(YouTubeSettingsStrings.INSTANCE.getMorpheDebugFeatureFlagsManagerToastCopied());
    }

    /**
     * Shows a dialog with the current flags as text, which can be shared with
     * another device to reproduce the same set of flags.
     */
    private void showImportExportDialog(Context context) {
        EditText editText = new EditText(context);
        editText.setTextSize(14);
        editText.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        editText.setSingleLine(false);
        editText.setText(buildExportText());

        Pair<Dialog, LinearLayout> dialogPair = CustomDialog.create(
                context,
                YouTubeSettingsStrings.INSTANCE.getMorpheDebugFeatureFlagsManagerImportExportTitle(),
                null,
                editText,
                YouTubeSettingsStrings.INSTANCE.getMorpheSettingsSave(),
                () -> importText(editText.getText().toString()),
                () -> {},
                YouTubeSettingsStrings.INSTANCE.getRevancedSettingsImportCopy(),
                () -> Utils.setClipboard(editText.getText().toString()),
                true
        );

        // Insert the file buttons between the text and the dialog buttons.
        dialogPair.second.addView(createFileButtons(context, editText), 2);

        dialogPair.first.show();
    }

    private LinearLayout createFileButtons(Context context, EditText editText) {
        Button buttonExport = CustomDialog.createButton(context, null,
                YouTubeSettingsStrings.INSTANCE.getMorpheSettingsExportFile(),
                () -> exportToFile(editText.getText().toString()), false, false);
        Button buttonImport = CustomDialog.createButton(context, null,
                YouTubeSettingsStrings.INSTANCE.getMorpheSettingsImportFile(),
                () -> importFromFile(editText), false, false);

        return CustomDialog.createButtonRow(context, buttonExport, buttonImport);
    }

    private static String exportFileName() {
        String appName = PackageUtils.getAppLabel().replaceAll("\\s+", "_");
        String date = new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date());

        return appName + "_Feature_Flags_" + date + ".txt";
    }

    private void exportToFile(String text) {
        TextFileExport.save(activity, exportFileName(), List.of(text), error -> Utils.showToastShort(error == null
                ? YouTubeSettingsStrings.INSTANCE.getMorpheDebugFeatureFlagsManagerExportFileSuccess()
                : YouTubeSettingsStrings.INSTANCE.getMorpheDebugFeatureFlagsManagerExportFileFailed()));
    }

    private void importFromFile(EditText editText) {
        Reseam.openFile(activity, List.of("text/plain"), uri -> {
            String text = readText(uri);
            if (text == null) {
                Utils.showToastShort(
                        YouTubeSettingsStrings.INSTANCE.getMorpheDebugFeatureFlagsManagerImportFileFailed());
                return;
            }

            editText.setText(text);
            Utils.showToastShort(
                    YouTubeSettingsStrings.INSTANCE.getMorpheDebugFeatureFlagsManagerImportFileSuccess());
        });
    }

    /**
     * @return The text of the picked file, or null if it could not be read.
     */
    @Nullable
    private String readText(Uri file) {
        try (InputStream in = activity.getContentResolver().openInputStream(file)) {
            if (in == null) return null;

            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buffer = new byte[8192];
            int read;
            while ((read = in.read(buffer)) != -1) {
                out.write(buffer, 0, read);
            }

            return new String(out.toByteArray(), StandardCharsets.UTF_8);
        } catch (Exception ex) {
            Logger.printException(() -> "Could not read " + file, ex);
            return null;
        }
    }

    /**
     * @return The flags that are in the given state, in ascending order.
     */
    private List<Long> flagsWithState(FlagState state) {
        List<Long> flags = new ArrayList<>();
        for (Map.Entry<Long, FlagState> entry : flagStates.entrySet()) {
            if (entry.getValue() == state) flags.add(entry.getKey());
        }

        return flags;
    }

    private String buildExportText() {
        List<Long> on = new ArrayList<>();
        List<Long> off = new ArrayList<>();
        for (Long flag : flagStates.keySet()) {
            if (Boolean.TRUE.equals(loggedFlagStates.get(flag))) {
                on.add(flag);
            } else {
                off.add(flag);
            }
        }

        return "app=" + Utils.getAppVersionName()
                + "\nblocked=" + EnableDebuggingPatch.serializeFlags(flagsWithState(FlagState.BLOCKED), ',')
                + "\nforced=" + EnableDebuggingPatch.serializeFlags(flagsWithState(FlagState.FORCED), ',')
                + "\non=" + EnableDebuggingPatch.serializeFlags(on, ',')
                + "\noff=" + EnableDebuggingPatch.serializeFlags(off, ',');
    }

    /**
     * Stages exported text until the manager's Save button is pressed.
     * Lines containing only flag IDs are treated as blocked flags, so copied IDs can also be pasted.
     */
    private void importText(String text) {
        try {
            TreeSet<Long> blocked = new TreeSet<>();
            TreeSet<Long> forced = new TreeSet<>();

            for (String line : text.split("\n")) {
                String trimmed = line.trim();
                if (trimmed.isEmpty() || trimmed.startsWith("#")) continue;

                final int separator = trimmed.indexOf('=');
                String key = separator < 0 ? "blocked" : trimmed.substring(0, separator).trim();
                String value = separator < 0 ? trimmed : trimmed.substring(separator + 1);

                switch (key) {
                    case "blocked": blocked.addAll(EnableDebuggingPatch.parseFlags(value)); break;
                    case "forced": forced.addAll(EnableDebuggingPatch.parseFlags(value)); break;
                    default: break; // Ignore diagnostic flags (on/off) and metadata (app version).
                }
            }

            blocked.removeAll(FLAGS_TO_IGNORE);
            forced.removeAll(FLAGS_TO_IGNORE);

            if (blocked.isEmpty() && forced.isEmpty()) {
                Utils.showToastLong(YouTubeSettingsStrings.INSTANCE.getMorpheDebugFeatureFlagsManagerImportFailed());
                return;
            }

            // Import edits the same draft as the state buttons. Cancel must discard both.
            flagStates.replaceAll((flag, state) -> FlagState.AUTO);
            for (Long flag : forced) {
                flagStates.put(flag, FlagState.FORCED);
            }
            for (Long flag : blocked) {
                flagStates.put(flag, FlagState.BLOCKED);
            }

            listView.clearChoices();
            adapter.refresh();
            updateChips();
            updateBottomBar();

            Utils.showToastShort(YouTubeSettingsStrings.INSTANCE.morpheDebugFeatureFlagsManagerImportSuccess(
                    String.valueOf(blocked.size() + forced.size())));
        } catch (Exception ex) {
            Logger.printException(() -> "Could not import feature flags", ex);
        }
    }

    /**
     * Explains the binary search, then starts it.
     */
    private void showBisectStartDialog(Context context, Dialog managerDialog) {
        // Only an active flag can cause a behavior that is present, and blocking a flag
        // the app already has off would only add steps to the search.
        List<Long> candidates = new ArrayList<>();
        for (Map.Entry<Long, FlagState> entry : flagStates.entrySet()) {
            if (FlagFilter.ACTIVE.matches(entry.getValue(), loggedFlagStates.get(entry.getKey()))) {
                candidates.add(entry.getKey());
            }
        }

        if (candidates.isEmpty()) {
            CustomDialog.create(
                    context,
                    YouTubeSettingsStrings.INSTANCE.getMorpheDebugFeatureFlagsManagerBisectTitle(),
                    YouTubeSettingsStrings.INSTANCE.getMorpheDebugFeatureFlagsManagerBisectNoCandidates(),
                    null,
                    null,
                    null,
                    () -> {},
                    null,
                    null,
                    false
            ).first.show();
            return;
        }

        CustomDialog.create(
                context,
                YouTubeSettingsStrings.INSTANCE.getMorpheDebugFeatureFlagsManagerBisectTitle(),
                YouTubeSettingsStrings.INSTANCE.morpheDebugFeatureFlagsManagerBisectStartMessage(
                        String.valueOf(candidates.size())),
                null,
                YouTubeSettingsStrings.INSTANCE.getMorpheDebugFeatureFlagsManagerBisectStartButton(),
                () -> {
                    // The search blocks flags on top of what is saved, so save the current list first.
                    persistFlagStates();
                    FeatureFlagsBisect.start(candidates);
                    managerDialog.dismiss();
                    showRestartDialog(context);
                },
                () -> {},
                null,
                null,
                false
        ).first.show();
    }

    /**
     * Shows the three answers of a binary search in progress.
     */
    private void showBisectDialog(Context context, FeatureFlagsBisect bisect) {
        Pair<Dialog, LinearLayout> dialogPair = CustomDialog.create(
                context,
                YouTubeSettingsStrings.INSTANCE.getMorpheDebugFeatureFlagsManagerBisectTitle(),
                YouTubeSettingsStrings.INSTANCE.morpheDebugFeatureFlagsManagerBisectStatus(
                        String.valueOf(bisect.getStep()), String.valueOf(bisect.getRemainingCount()),
                        String.valueOf(bisect.getTestingCount())),
                null,
                null,
                null,
                () -> {},
                null,
                null,
                false
        );

        Dialog dialog = dialogPair.first;
        LinearLayout mainLayout = dialogPair.second;

        LinearLayout buttons = new LinearLayout(context);
        buttons.setOrientation(LinearLayout.VERTICAL);
        buttons.addView(createBisectButton(context, dialog,
                YouTubeSettingsStrings.INSTANCE.getMorpheDebugFeatureFlagsManagerBisectPresent(), true,
                () -> answerBisect(context, bisect, true)));
        buttons.addView(createBisectButton(context, dialog,
                YouTubeSettingsStrings.INSTANCE.getMorpheDebugFeatureFlagsManagerBisectAbsent(), false,
                () -> answerBisect(context, bisect, false)));
        buttons.addView(createBisectButton(context, dialog,
                YouTubeSettingsStrings.INSTANCE.getMorpheDebugFeatureFlagsManagerBisectCancel(), false,
                () -> {
                    bisect.cancel();
                    Utils.showToastShort(
                            YouTubeSettingsStrings.INSTANCE.getMorpheDebugFeatureFlagsManagerBisectCanceled());
                    showRestartDialog(context);
                }));

        // Insert the answers before the dialog button row.
        mainLayout.addView(buttons, mainLayout.getChildCount() - 1,
                new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        dialog.show();
    }

    private Button createBisectButton(Context context, Dialog dialog, String text,
                                      boolean isOkButton, Runnable action) {
        Button button = CustomDialog.createButton(context, dialog, text, action, isOkButton, true);

        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, Dim.dp36);
        params.setMargins(0, Dim.dp8, 0, 0);
        button.setLayoutParams(params);

        return button;
    }

    private void answerBisect(Context context, FeatureFlagsBisect bisect, boolean behaviorPresent) {
        FeatureFlagsBisect.Result result = bisect.answer(behaviorPresent);
        if (result == FeatureFlagsBisect.Result.CONTINUE) {
            showRestartDialog(context);
            return;
        }

        String message;
        if (result == FeatureFlagsBisect.Result.FOUND) {
            message = YouTubeSettingsStrings.INSTANCE.morpheDebugFeatureFlagsManagerBisectFound(
                    String.valueOf(bisect.getFoundFlag()));
        } else {
            // If the behavior went away during the search then a flag is involved,
            // just not a single one that the search can point at.
            message = bisect.behaviorEverAbsent()
                    ? YouTubeSettingsStrings.INSTANCE.getMorpheDebugFeatureFlagsManagerBisectExhaustedMultiple()
                    : YouTubeSettingsStrings.INSTANCE.getMorpheDebugFeatureFlagsManagerBisectExhausted();
        }

        CustomDialog.create(
                context,
                YouTubeSettingsStrings.INSTANCE.getMorpheDebugFeatureFlagsManagerBisectTitle(),
                message,
                null,
                null,
                () -> showRestartDialog(context),
                null,
                null,
                null,
                false
        ).first.show();
    }

    /**
     * Restarts the app once the dialog is closed, so the next step of the search runs on the new flags.
     */
    private static void showRestartDialog(Context context) {
        RestartDialog.show(context, null, 0, true);
    }

    /**
     * Saves the blocked and forced flags without any user feedback.
     */
    private void persistFlagStates() {
        List<Long> blocked = flagsWithState(FlagState.BLOCKED);
        List<Long> forced = flagsWithState(FlagState.FORCED);

        YouTubeSharedSettings.disabledFeatureFlags.setValue(EnableDebuggingPatch.serializeFlags(blocked));
        YouTubeSharedSettings.forcedFeatureFlags.setValue(EnableDebuggingPatch.serializeFlags(forced));

        Logger.printDebug(() -> "Feature flags saved. Blocked: " + blocked.size()
                + " forced: " + forced.size());
    }

    /**
     * Saves the flags. The restart dialog is shown when the settings are closed,
     * because the flags are settings that need a restart.
     */
    private void saveFlags() {
        persistFlagStates();
        Utils.showToastShort(YouTubeSettingsStrings.INSTANCE.getMorpheDebugFeatureFlagsManagerToastSaved());
    }

    /**
     * Resets all blocked and forced flags.
     */
    private void resetFlags() {
        YouTubeSharedSettings.disabledFeatureFlags.reset();
        YouTubeSharedSettings.forcedFeatureFlags.reset();
        Utils.showToastShort(YouTubeSettingsStrings.INSTANCE.getMorpheDebugFeatureFlagsManagerToastReset());
    }

    /**
     * A row showing a flag and its state, highlighted while selected.
     */
    private static class FlagRow extends LinearLayout implements Checkable {
        private final TextView flagText;
        private final ShapeDrawable background;
        private boolean checked;

        FlagRow(Context context) {
            super(context);
            setOrientation(HORIZONTAL);
            setGravity(Gravity.CENTER_VERTICAL);
            setPadding(Dim.dp12, Dim.dp8, Dim.dp12, Dim.dp8);

            background = CustomDialog.createRoundedBackground(8, Color.TRANSPARENT);
            setBackground(background);

            flagText = new TextView(context);
            flagText.setTextSize(15);
            flagText.setSingleLine(true);
            flagText.setEllipsize(TextUtils.TruncateAt.END);
            flagText.setTextColor(BaseThemeUtils.getAppForegroundColor());
            addView(flagText, new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));
        }

        void bind(long flag) {
            flagText.setText(String.valueOf(flag));
        }

        @Override
        public void setChecked(boolean checked) {
            this.checked = checked;
            int color = BaseThemeUtils.getAppForegroundColor();
            int alpha = 0x33;
            background.getPaint().setColor(checked
                    ? (alpha << 24) | (color & 0x00FFFFFF)
                    : Color.TRANSPARENT);
            invalidate();
        }

        @Override
        public boolean isChecked() {
            return checked;
        }

        @Override
        public void toggle() {
            setChecked(!checked);
        }

    }

    /**
     * Shows the flags of the current filter that match the search.
     */
    private class FlagAdapter extends BaseAdapter {
        private final Context context;
        private final List<Long> shownFlags = new ArrayList<>();
        private String searchQuery = "";

        FlagAdapter(Context context) {
            this.context = context;
        }

        void refresh() {
            shownFlags.clear();
            for (Map.Entry<Long, FlagState> entry : flagStates.entrySet()) {
                if (!filter.matches(entry.getValue(), loggedFlagStates.get(entry.getKey()))) continue;
                if (!searchQuery.isEmpty() && !String.valueOf(entry.getKey()).contains(searchQuery)) continue;
                shownFlags.add(entry.getKey());
            }
            notifyDataSetChanged();
        }

        @Override
        public int getCount() {
            return shownFlags.size();
        }

        @Override
        public Long getItem(int position) {
            return shownFlags.get(position);
        }

        @Override
        public long getItemId(int position) {
            return shownFlags.get(position);
        }

        @Override
        public View getView(int position, @Nullable View convertView, ViewGroup parent) {
            FlagRow row = convertView instanceof FlagRow
                    ? (FlagRow) convertView
                    : new FlagRow(context);

            row.bind(shownFlags.get(position));

            return row;
        }
    }
}
