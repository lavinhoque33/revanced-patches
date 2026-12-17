/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches/pull/4178
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to this code.
 * Licensed under the GNU General Public License v3.0.
 * Modified by lavinhoque33, 2026-12-04
 * Modified by lavin33, 2026-12-04.
 */

package app.morphe.extension.shared.patches;

import android.app.Activity;
import android.app.Dialog;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.view.Gravity;
import android.widget.LinearLayout;

import java.io.IOException;
import java.io.InputStreamReader;
import java.lang.ref.WeakReference;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicBoolean;

import app.morphe.extension.shared.requests.Requester;
import app.morphe.extension.shared.settings.PatchesUpdateSettings;
import app.morphe.extension.shared.ui.CustomDialog;
import app.morphe.extension.shared.utils.Logger;
import app.morphe.extension.shared.utils.Utils;
import app.reseam.runtime.Export;
import app.reseam.runtime.Reseam;
import app.reseam.runtime.StringTable;

public final class PatchesUpdateNoticePatch {
    private static final String BUNDLE = "rvx-lavin";
    private static final String FEED = "https://raw.githubusercontent.com/"
            + "lavinhoque33/revanced-patches/refs/heads/reseam-preview-feed/patches.json";
    private static final String[] MANAGERS = {"app.reseam.manager", "app.universal.patch.manager"};
    private static final String PREFIX = "revanced_patches_update_";
    private static final long CHECK_INTERVAL_MS = 24 * 60 * 60 * 1000L;
    private static final AtomicBoolean CHECKING = new AtomicBoolean();
    private static final StringTable STRINGS = new StringTable("reseam/" + BUNDLE + "/strings/SharedSettingsStrings");

    private PatchesUpdateNoticePatch() {}

    @Export
    public static void showNoticeIfNeeded(Activity activity) {
        check(activity, false);
    }

    @Export
    public static void checkNow(Activity activity) {
        check(activity, true);
    }

    private static void check(Activity activity, boolean manual) {
        String installed = Reseam.bundle(BUNDLE).getVersion();
        String selected = PatchesUpdateSettings.patchesUpdateNotice.getValue();
        if (!manual && "OFF".equals(selected)) return;

        long now = System.currentTimeMillis();
        long lastCheck = lastCheck();
        if (!manual && now >= lastCheck && now - lastCheck < CHECK_INTERVAL_MS) return;
        if (!CHECKING.compareAndSet(false, true)) {
            if (manual) Utils.showToastShort(text("checking"));
            return;
        }
        PatchesUpdateSettings.patchesUpdateLastCheck.setValue(Long.toString(now));
        WeakReference<Activity> owner = new WeakReference<>(activity);
        String channel = "OFF".equals(selected) ? PatchesUpdateData.defaultChannel(installed) : selected;
        Utils.runOnBackgroundThread(() -> {
            try {
                var release = fetch(installed, channel);
                if (release == null) {
                    if (manual) Utils.showToastShort(text("current"));
                    return;
                }
                String notes = PatchesUpdateData.releaseNotes(release.notes);
                Utils.runOnMainThread(() -> {
                    Activity active = owner.get();
                    if (active == null || active.isFinishing() || active.isDestroyed()) return;
                    if (!manual && (!channel.equals(PatchesUpdateSettings.patchesUpdateNotice.getValue())
                            || skippedVersions().contains("\n" + release.version + "\n"))) return;

                    try {
                        showDialog(active, installed, release.version, notes);
                    } catch (Exception exception) {
                        reportFailure(manual, exception);
                    }
                });
            } catch (Exception exception) {
                // Missing connectivity, an unpublished index or invalid JSON must not interrupt startup.
                reportFailure(manual, exception);
            } finally {
                CHECKING.set(false);
            }
        });
    }

    /** Only a manual Check now tells the user that it failed; the automatic check stays silent. */
    private static void reportFailure(boolean manual, Exception exception) {
        Logger.printDebug(() -> "Patches update check failed: " + exception);
        if (manual) Utils.showToastShort(text("error"));
    }

    private static long lastCheck() {
        try {
            return Long.parseLong(PatchesUpdateSettings.patchesUpdateLastCheck.getValue());
        } catch (NumberFormatException ignored) {
            return 0;
        }
    }

    private static PatchesUpdateData.Release fetch(String installed, String channel) throws IOException {
        HttpURLConnection connection = Requester.openDirectConnection(new URL(FEED));
        try {
            connection.setConnectTimeout(5000);
            connection.setReadTimeout(10000);
            if (connection.getResponseCode() != HttpURLConnection.HTTP_OK) {
                throw new IOException("Patches index HTTP " + connection.getResponseCode());
            }
            try (var input = new InputStreamReader(connection.getInputStream(), StandardCharsets.UTF_8)) {
                return PatchesUpdateData.selectRelease(installed, channel, input);
            }
        } finally {
            connection.disconnect();
        }
    }

    private static void showDialog(Activity activity, String installed, String latest, String notes) {
        String message = STRINGS.format(PREFIX + "message", installed, latest);
        if (!notes.isEmpty()) message += "\n\n" + notes;

        var pair = CustomDialog.create(activity, text("title"), message,
                null, null, null, null, null, null, true);
        Dialog dialog = pair.first;
        LinearLayout layout = pair.second;
        LinearLayout buttons = (LinearLayout) layout.getChildAt(layout.getChildCount() - 1);
        buttons.setOrientation(LinearLayout.VERTICAL);
        buttons.setGravity(Gravity.END);
        addButton(buttons, dialog, text("manager"), () -> openManager(activity), true);
        addButton(buttons, dialog, text("later"), null, false);
        addButton(buttons, dialog, text("skip"), () -> {
            String skipped = skippedVersions();
            String entry = "\n" + latest + "\n";
            if (!skipped.contains(entry)) {
                PatchesUpdateSettings.patchesUpdateSkippedVersions.setValue(skipped + entry);
            }
        }, false);
        dialog.setOnDismissListener(ignored ->
                PatchesUpdateSettings.patchesUpdateLastCheck.setValue(Long.toString(System.currentTimeMillis())));
        dialog.show();
    }

    private static String skippedVersions() {
        return PatchesUpdateSettings.patchesUpdateSkippedVersions.getValue();
    }

    private static void addButton(LinearLayout buttons, Dialog dialog, String label, Runnable action, boolean primary) {
        var button = CustomDialog.createButton(buttons.getContext(), dialog, label, action, primary, true);
        var parameters = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, Utils.dipToPixels(36));
        parameters.topMargin = Utils.dipToPixels(8);
        buttons.addView(button, parameters);
    }

    private static void openManager(Activity activity) {
        for (String manager : MANAGERS) {
            try {
                // Starting another app does not require package visibility or a manifest query.
                activity.startActivity(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
                        .setPackage(manager));
                return;
            } catch (ActivityNotFoundException ignored) {
                // Try the other compatible manager.
            }
        }
        Utils.showToastShort(text("no_manager"));
    }

    private static String text(String name) {
        return STRINGS.get(PREFIX + name);
    }
}
