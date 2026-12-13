/*
 * Copyright (C) 2026 lavin33
 * Licensed under the GNU General Public License v3.0.
 * Written by lavin33, 2026-12-13
 * Modified by lavin33, 2026-12-04
 */

package com.lavin33.rvx.runtime;

import android.app.Service;
import android.content.Intent;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.IBinder;
import android.os.RemoteException;
import android.util.Log;

import app.morphe.extension.shared.runtime.RuntimeProtocol;

public final class RuntimeService extends Service {
    static final String TAG = "RVXRuntime";

    private static volatile RuntimeService activeService;

    private ClientChannel youtube;
    private ClientChannel music;

    private final RuntimeProtocol.Endpoint endpoint = new RuntimeProtocol.Endpoint() {
        @Override
        protected boolean register(String pkg, IBinder callback) {
            ClientChannel channel;
            if (RuntimeProtocol.YOUTUBE.equals(pkg)) {
                channel = youtube;
            } else if (RuntimeProtocol.MUSIC.equals(pkg)) {
                channel = music;
            } else {
                Log.w(TAG, "Registration rejected: unknown client");
                return false;
            }

            if (!RuntimeProtocol.caller(RuntimeService.this, pkg) || callback == null) {
                Log.w(TAG, "Registration rejected: unauthorized caller or missing callback");
                return false;
            }

            // Never call back on the incoming Binder thread, which still has the client's identity.
            return channel.post(() -> channel.register(callback));
        }
    };

    @Override
    public void onCreate() {
        super.onCreate();
        youtube = new ClientChannel(RuntimeProtocol.YOUTUBE);
        music = new ClientChannel(RuntimeProtocol.MUSIC);
        activeService = this;
    }

    @Override
    public IBinder onBind(Intent intent) {
        return endpoint;
    }

    @Override
    public void onDestroy() {
        activeService = null;
        youtube.close();
        music.close();
        super.onDestroy();
    }

    static void deliverPendingVideoDelay() {
        RuntimeService service = activeService;
        if (service != null) {
            ClientChannel channel = service.youtube;
            channel.post(channel::deliverDelay);
        }
    }

    /** Owns one app's registration and serializes its outbound calls without blocking the other app. */
    private final class ClientChannel {
        private final String pkg;
        private final HandlerThread thread;
        private final Handler worker;
        private boolean closed;
        private Client current;

        private ClientChannel(String pkg) {
            this.pkg = pkg;
            thread = new HandlerThread("RVXRuntime-" + pkg);
            thread.start();
            worker = new Handler(thread.getLooper());
        }

        private synchronized boolean post(Runnable task) {
            return !closed && worker.post(task);
        }

        private void register(IBinder callback) {
            Client client = new Client(callback);
            try {
                callback.linkToDeath(client, 0);
            } catch (RemoteException e) {
                Log.i(TAG, "Callback already dead: " + pkg);
                return;
            }

            disconnect();
            current = client;
            Log.i(TAG, "Registered callback: " + pkg);

            try {
                if (!RuntimeProtocol.ping(callback)) {
                    Log.w(TAG, "Ping rejected: " + pkg);
                    disconnect();
                    return;
                }
            } catch (RemoteException e) {
                onCallbackGone();
                return;
            }

            Log.i(TAG, "Ping acknowledged: " + pkg);
            if (RuntimeProtocol.YOUTUBE.equals(pkg)) {
                deliverDelay();
            }
        }

        private void deliverDelay() {
            if (current == null) return;

            PendingVideoDelay store = PendingVideoDelay.get(RuntimeService.this);
            PendingVideoDelay.Request request = store.latest();
            if (request == null) return;

            try {
                if (!RuntimeProtocol.delay(current.callback, request.millis)) {
                    Log.w(TAG, "Video delay not acknowledged; still pending");
                    return;
                }
            } catch (RemoteException e) {
                onCallbackGone();
                return;
            }

            Log.i(TAG, "Video delay acknowledged: " + request.millis + " ms");
            store.acknowledge(request);
        }

        private void onCallbackGone() {
            Log.i(TAG, "Callback disconnected: " + pkg);
            disconnect();
        }

        private void disconnect() {
            if (current != null) {
                current.callback.unlinkToDeath(current, 0);
                current = null;
            }
        }

        private synchronized void close() {
            closed = true;
            worker.post(this::disconnect);
            thread.quitSafely();
        }

        private final class Client implements IBinder.DeathRecipient {
            private final IBinder callback;

            private Client(IBinder callback) {
                this.callback = callback;
            }

            @Override
            public void binderDied() {
                post(() -> {
                    if (current == this) onCallbackGone();
                });
            }
        }
    }
}
