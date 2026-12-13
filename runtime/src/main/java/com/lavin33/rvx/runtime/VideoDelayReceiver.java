/*
 * Copyright (C) 2026 lavin33
 * Licensed under the GNU General Public License v3.0.
 * Written by lavin33, 2026-12-13
 * Modified by lavin33, 2026-12-04
 */

package com.lavin33.rvx.runtime;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.BadParcelableException;
import android.os.Bundle;
import android.util.Log;

import java.util.concurrent.Executor;
import java.util.concurrent.Executors;

/** Explicit, DUMP-protected shell automation entry point. */
public final class VideoDelayReceiver extends BroadcastReceiver {
    private static final String ACTION_SET_VIDEO_DELAY = "app.morphe.extension.youtube.SET_VIDEO_DELAY";
    private static final String EXTRA_DELAY_MS = "delay_ms";
    private static final Executor STORAGE = Executors.newSingleThreadExecutor();

    @Override
    public void onReceive(Context context, Intent intent) {
        if (intent.getComponent() == null || !ACTION_SET_VIDEO_DELAY.equals(intent.getAction())) return;

        final int millis;
        try {
            millis = parseDelay(intent.getExtras());
        } catch (BadParcelableException | NumberFormatException e) {
            Log.w(RuntimeService.TAG, "Video delay broadcast rejected: expected an integer delay_ms");
            return;
        }

        Context application = context.getApplicationContext();
        PendingResult result = goAsync();
        STORAGE.execute(() -> {
            try {
                if (PendingVideoDelay.get(application).replace(millis)) {
                    RuntimeService.deliverPendingVideoDelay();
                }
            } finally {
                result.finish();
            }
        });
    }

    @SuppressWarnings("deprecation") // Bundle.get distinguishes the supported extra types with one lookup.
    private static int parseDelay(Bundle extras) {
        Object value = extras == null ? null : extras.get(EXTRA_DELAY_MS);
        if (value instanceof Integer) return (Integer) value;
        if (value instanceof String) return Integer.parseInt(((String) value).trim());
        throw new NumberFormatException();
    }
}
