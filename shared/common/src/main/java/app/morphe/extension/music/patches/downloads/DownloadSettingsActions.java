/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0.
 * Modified by lavinhoque33, 2026-12-04.
 */
package app.morphe.extension.music.patches.downloads;

import static app.morphe.extension.music.patches.downloads.DownloadUi.str;

import android.app.Activity;
import android.app.Dialog;
import android.content.Context;
import android.util.Pair;
import android.widget.ArrayAdapter;
import android.widget.LinearLayout;
import android.widget.ListView;

import java.util.Locale;

import app.morphe.extension.music.settings.MiscellaneousSettings;
import app.morphe.extension.shared.patches.glassmenus.GlassMenusPatch;
import app.morphe.extension.shared.ui.CustomDialog;
import app.morphe.extension.shared.utils.Utils;
import app.reseam.runtime.Export;

/** Settings actions for the global download method and the two independent stores. */
public final class DownloadSettingsActions {
    private static final String METHOD = "morphe_music_download_method_";

    private DownloadSettingsActions() {}

    @Export
    public static boolean isDelegated() {
        return NativeDownloads.method() == DownloadMethod.DELEGATED;
    }

    @Export
    public static boolean keepsDownloads() {
        return !isDelegated();
    }

    @Export
    public static boolean isStream() {
        return NativeDownloads.method() == DownloadMethod.STREAM;
    }

    @Export
    public static void selectMethod(Context context) {
        DownloadMethod[] methods = NativeDownloads.streamSupported()
                ? DownloadMethod.values() : new DownloadMethod[]{DownloadMethod.DEVICE_FILES, DownloadMethod.DELEGATED};
        String[] titles = new String[methods.length];
        StringBuilder help = new StringBuilder();
        DownloadMethod current = NativeDownloads.method();
        int selected = 0;
        for (int i = 0; i < methods.length; i++) {
            DownloadMethod method = methods[i];
            String id = method.name().toLowerCase(Locale.ROOT);
            titles[i] = str(METHOD + "entry_" + id);
            if (i != 0) help.append("\n\n");
            help.append(titles[i]).append('\n').append(str(METHOD + "help_" + id));
            if (method == current) selected = i;
        }
        String details = help.toString();
        Pair<Dialog, LinearLayout> picker = CustomDialog.create(context, str(METHOD + "title"), null, null,
                null, null, () -> {}, str(METHOD + "info"), () -> show(context, CustomDialog.create(context,
                        str(METHOD + "info_title"), details, null, null, () -> {}, null, null, null, true)), false);

        ListView list = new ListView(context);
        list.setChoiceMode(ListView.CHOICE_MODE_SINGLE);
        list.setDividerHeight(0);
        list.setAdapter(new ArrayAdapter<>(context, android.R.layout.simple_list_item_single_choice, titles));
        list.setItemChecked(selected, true);
        picker.second.addView(list, picker.second.getChildCount() - 1, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        list.setOnItemClickListener((parent, row, position, id) -> {
            MiscellaneousSettings.downloadMethod.setValue(methods[position].name());
            OfflineStreamBrowse.notifyBrowseChanged();
            picker.first.dismiss();
        });
        show(context, picker);
    }

    @Export
    public static void openDownloads(Context context) {
        OfflineReplayHooks.openList(context);
    }

    @Export
    public static void exportDeviceFiles(Context context) {
        Activity activity = context instanceof Activity host ? host : Utils.getActivity();
        if (activity != null) MusicDeviceExport.show(activity);
    }

    @Export
    public static void streamDownloads(Context context) {
        Utils.runOnBackgroundThread(() -> {
            StreamDownloads.Summary copies = StreamDownloads.summary();
            StreamDownloads.DeleteAll offer = StreamDownloads.deleteAllOf(copies, StreamDownloads.hasStreamWork());
            Utils.runOnMainThread(() -> confirm(context, copies, offer));
        });
    }

    private static void confirm(Context context, StreamDownloads.Summary copies, StreamDownloads.DeleteAll offer) {
        if (context instanceof Activity activity && (activity.isFinishing() || activity.isDestroyed())) return;
        if (offer == StreamDownloads.DeleteAll.NOTHING) {
            Utils.showToastShort(str("morphe_music_stream_downloads_none"));
            return;
        }
        String label = offer == StreamDownloads.DeleteAll.CANCEL
                ? str("morphe_music_stream_downloads_cancel_confirm") : null;
        show(context, CustomDialog.create(context, str(StreamDownloads.confirmTitleKey(offer)),
                StreamDownloads.confirmMessage(copies, offer, DownloadUi::str, Locale.getDefault()), null, label,
                () -> Utils.runOnBackgroundThread(() -> {
                    int deleted = StreamDownloads.deleteAll();
                    Utils.runOnMainThread(() -> Utils.showToastShort(
                            StreamDownloads.doneText(offer, deleted, DownloadUi::str)));
                }), () -> {}, null, null, true));
    }

    private static void show(Context context, Pair<Dialog, LinearLayout> dialog) {
        if (GlassMenusPatch.isPatchIncluded()) GlassMenusPatch.onSlideDialog(dialog.first, dialog.second, context);
        dialog.first.show();
    }
}
