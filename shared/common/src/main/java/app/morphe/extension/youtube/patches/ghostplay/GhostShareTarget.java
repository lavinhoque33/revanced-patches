/*
 * Copyright (C) 2026 lavin33.
 * Licensed under the GNU General Public License v3.0.
 * Modified by lavin33, 2026-12-04.
 */
package app.morphe.extension.youtube.patches.ghostplay;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.ServiceConnection;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.RemoteException;

import app.morphe.extension.shared.runtime.GhostProtocol;
import app.morphe.extension.shared.runtime.RuntimeClient;
import app.morphe.extension.shared.runtime.RuntimeProtocol;
import app.morphe.extension.shared.utils.Logger;
import app.morphe.extension.shared.utils.Utils;

/**
 * Serializes opt-in changes to the mounted share target in the signed companion.
 * The patch's change hooks call {@link GhostExternalLinks#syncShareTarget()}, which requests the sync.
 */
final class GhostShareTarget implements ServiceConnection {
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static final ComponentName SERVICE = new ComponentName(RuntimeProtocol.PACKAGE, GhostProtocol.SERVICE);
    private static final long BIND_TIMEOUT_MS = 10_000;
    private static final Runnable SYNC = GhostShareTarget::sync;

    // All connection state changes run on the main thread; the single in-flight IPC does not.
    private static Context application;
    private static GhostShareTarget connection;
    private static boolean dirty;

    private final Runnable timeout = this::finish;
    private boolean updating;

    private GhostShareTarget() {}

    static boolean optedIn() {
        return GhostExternalLinks.isPatchIncluded() && GhostExternalLinks.isShareOptedIn();
    }

    static void runtimeReady(Context context) {
        if (application == null) application = context.getApplicationContext();
        requestSync();
    }

    static void requestSync() {
        MAIN.removeCallbacks(SYNC);
        MAIN.post(SYNC);
    }

    private static void sync() {
        if (application == null || !RuntimeClient.status().ghost) return;
        if (connection != null) {
            dirty = true;
            return;
        }
        if (!RuntimeProtocol.trusted(application, RuntimeProtocol.PACKAGE)) return;

        var next = new GhostShareTarget();
        try {
            if (application.bindService(new Intent().setComponent(SERVICE), next, Context.BIND_AUTO_CREATE)) {
                connection = next;
                MAIN.postDelayed(next.timeout, BIND_TIMEOUT_MS);
                return;
            }
            application.unbindService(next);
        } catch (SecurityException unavailable) {
            Logger.printDebug(() -> "Ghost share service is unavailable", unavailable);
        }
    }

    @Override
    public void onServiceConnected(ComponentName component, IBinder endpoint) {
        if (connection != this || updating) return;
        MAIN.removeCallbacks(timeout);
        updating = true;
        Utils.runOnBackgroundThread(() -> {
            try {
                if (RuntimeProtocol.trusted(application, RuntimeProtocol.PACKAGE)
                        && !GhostProtocol.configure(endpoint, optedIn())) {
                    Logger.printDebug(() -> "Runtime declined Ghost share target configuration");
                }
            } catch (RemoteException | RuntimeException unavailable) {
                Logger.printDebug(() -> "Ghost share target configuration failed", unavailable);
            } finally {
                MAIN.post(this::finish);
            }
        });
    }

    @Override public void onServiceDisconnected(ComponentName name) { if (!updating) finish(); }
    @Override public void onBindingDied(ComponentName name) { if (!updating) finish(); }
    @Override public void onNullBinding(ComponentName name) { finish(); }

    private void finish() {
        if (connection != this) return;
        MAIN.removeCallbacks(timeout);
        connection = null;
        application.unbindService(this);
        if (dirty) {
            dirty = false;
            requestSync();
        }
    }
}
