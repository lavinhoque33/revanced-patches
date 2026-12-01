/*
 * Copyright (C) 2026 Dmitry Cherednichenko (dmitrcher)
 * Licensed under the GNU General Public License v3.0.
 * Written by dmitrcher, 2026-12-01.
 * Modified by lavinhoque33, 2026-11-30.
 */
package app.morphe.extension.music.patches.downloads;

import android.annotation.SuppressLint;
import android.app.Notification;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Build;
import android.widget.Toast;

import app.morphe.extension.shared.utils.Utils;

/** User-controlled pauses for resumable Stream playlist downloads. */
final class PlaylistPause {
    private static final String ACTION = "app.morphe.music.downloads.PLAYLIST_CONTROL";
    private static final String PREFS = "rvx_playlist_pauses";
    private static final String NOTIFICATION_TAG = "rvx.paused.";
    private static final int NOTIFICATION_ID = 1;
    private static boolean registered;

    private PlaylistPause() {}

    private static SharedPreferences preferences(Context context) {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    static boolean blocksAutomaticResume(String id) {
        Context context = Utils.getContext();
        String title = preferences(context).getString(id, null);
        if (title == null) return false;

        showPaused(context, id, title);
        return true;
    }

    static void clear(String id) {
        Context context = Utils.getContext();
        var preferences = preferences(context);
        if (!preferences.contains(id)) return;

        preferences.edit().remove(id).apply();
        NotificationManager manager = LocalDownloadManager.notificationManager(context);
        if (manager != null) manager.cancel(NOTIFICATION_TAG + id, NOTIFICATION_ID);
    }

    static Notification addPauseAction(Context context, Notification notification,
                                       String key, String title, int progress) {
        if (progress < 0 || !key.startsWith("playlist:")) return notification;

        String id = key.substring("playlist:".length());
        if (!PlaylistDownloads.isStreamRunning(id)) return notification;

        return addAction(context, notification, id, title, false);
    }

    private static synchronized void register(Context context) {
        if (registered) return;

        Context app = context.getApplicationContext();
        IntentFilter filter = new IntentFilter(ACTION);
        filter.addDataScheme("rvx-playlist-control");
        BroadcastReceiver receiver = new Receiver();
        if (Build.VERSION.SDK_INT >= 33) {
            app.registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED);
        } else {
            // The token is private on Android versions without RECEIVER_NOT_EXPORTED.
            app.registerReceiver(receiver, filter);
        }
        registered = true;
    }

    private static final String TOKEN = java.util.UUID.randomUUID().toString();

    private static Notification addAction(Context context, Notification notification,
                                          String id, String title, boolean resume) {
        register(context);
        String operation = resume ? "resume" : "pause";
        Uri data = new Uri.Builder().scheme("rvx-playlist-control").authority(operation)
                .appendPath(id).build();
        Intent intent = new Intent(ACTION, data).setPackage(context.getPackageName())
                .putExtra("token", TOKEN).putExtra("title", title);
        PendingIntent button = PendingIntent.getBroadcast(context, 0, intent,
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        return Notification.Builder.recoverBuilder(context, notification)
                .addAction(new Notification.Action.Builder(null, label(context, resume), button).build()).build();
    }

    private static boolean russian(Context context) {
        return "ru".equals(context.getResources().getConfiguration().getLocales().get(0).getLanguage());
    }

    private static String label(Context context, boolean resume) {
        if (russian(context)) return resume ? "Продолжить" : "Пауза";
        return resume ? "Resume" : "Pause";
    }

    @SuppressLint("NotificationPermission")
    private static void showPaused(Context context, String id, String title) {
        NotificationManager manager = LocalDownloadManager.notificationManager(context);
        if (manager == null || !manager.areNotificationsEnabled()) return;

        String text = russian(context) ? "Загрузка на паузе" : "Download paused";
        Notification notification = LocalDownloadManager.buildDownloadNotification(context, title, -1, false, text);
        manager.notify(NOTIFICATION_TAG + id, NOTIFICATION_ID, addAction(context, notification, id, title, true));
    }

    static final class Receiver extends BroadcastReceiver {
        @Override public void onReceive(Context context, Intent intent) {
            if (!TOKEN.equals(intent.getStringExtra("token")) || intent.getData() == null) return;

            Uri data = intent.getData();
            String id = data.getLastPathSegment();
            if (id == null) return;

            if ("pause".equals(data.getAuthority())) {
                String title = intent.getStringExtra("title");
                if (title == null) title = "YouTube Music";
                synchronized (PlaylistSync.MUTATION) {
                    if (!PlaylistDownloads.isStreamRunning(id)) return;
                    preferences(context).edit().putString(id, title).apply();
                    PlaylistDownloads.onSourceRemoved(id);
                }
                showPaused(context, id, title);
            } else if ("resume".equals(data.getAuthority()) && preferences(context).contains(id)) {
                if (PlaylistDownloads.isRunning(id) || !Utils.isInternetReachable()) {
                    String text = russian(context) ? "Подожди немного или проверь подключение"
                            : "Wait a moment or check your connection";
                    Toast.makeText(context, text, Toast.LENGTH_SHORT).show();
                    return;
                }
                PlaylistDownloads.resume(id);
            }
        }
    }
}
