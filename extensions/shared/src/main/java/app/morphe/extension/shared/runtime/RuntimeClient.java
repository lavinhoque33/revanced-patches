/*
 * Copyright (C) 2026 lavin33
 * Licensed under the GNU General Public License v3.0 or later.
 * Written by lavin33, 2026-12-04.
 * Modified by lavin33, 2026-12-04
 */

package app.morphe.extension.shared.runtime;

import android.app.Activity;
import android.app.ActivityManager;
import android.app.Application;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.ServiceConnection;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.os.DeadObjectException;
import android.os.IBinder;
import android.os.Process;
import android.os.RemoteException;
import android.util.Log;

import java.util.List;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

import app.morphe.extension.shared.patches.PatchStatus;
import app.morphe.extension.youtube.patches.VideoDelayReceiver;

/** A process-wide connection for the original YouTube and YouTube Music packages. */
public final class RuntimeClient implements Application.ActivityLifecycleCallbacks {
    private static final String TAG = "RVXRuntime";
    private static boolean started;

    private final Application application;
    private final String packageName;
    private final ThreadPoolExecutor worker = new ThreadPoolExecutor(
            0, 1, 10, TimeUnit.SECONDS, new LinkedBlockingQueue<>());

    // Only accessed by the serial worker.
    private Connection connection;

    public static synchronized void start(Application application) {
        if (started || PatchStatus.GmsCoreSupport()) return;

        String packageName = application.getPackageName();
        if (!RuntimeProtocol.YOUTUBE.equals(packageName) && !RuntimeProtocol.MUSIC.equals(packageName)) return;

        started = true;
        RuntimeClient client = new RuntimeClient(application, packageName);
        client.worker.execute(client::initialize);
    }

    private RuntimeClient(Application application, String packageName) {
        this.application = application;
        this.packageName = packageName;
    }

    private void initialize() {
        try {
            if (!isMainProcess() || !RuntimeProtocol.trusted(application, packageName)) return;

            application.registerActivityLifecycleCallbacks(this);
            bind("startup");
        } catch (RuntimeException exception) {
            Log.w(TAG, "Client startup failed: " + packageName);
        }
    }

    private boolean isMainProcess() {
        String mainProcess = application.getApplicationInfo().processName;
        if (Build.VERSION.SDK_INT >= 28) {
            return mainProcess.equals(Application.getProcessName());
        }

        ActivityManager manager = application.getSystemService(ActivityManager.class);
        List<ActivityManager.RunningAppProcessInfo> processes =
                manager == null ? null : manager.getRunningAppProcesses();
        if (processes != null) {
            int pid = Process.myPid();
            for (ActivityManager.RunningAppProcessInfo process : processes) {
                if (process.pid == pid) return mainProcess.equals(process.processName);
            }
        }
        return false;
    }

    private void bind(String reason) {
        if (connection != null) return;

        try {
            if (!RuntimeProtocol.trusted(application, RuntimeProtocol.PACKAGE)) {
                logVisibilityFailure(reason);
                return;
            }
        } catch (RuntimeException exception) {
            Log.w(TAG, "Runtime visibility check failed: " + packageName + " (" + reason + ")");
            return;
        }

        Log.i(TAG, "Runtime visibility=trusted: " + packageName + " (" + reason + ")");
        Intent intent = new Intent().setClassName(RuntimeProtocol.PACKAGE, RuntimeProtocol.SERVICE);
        connection = new Connection();
        try {
            if (application.bindService(intent, connection, Context.BIND_AUTO_CREATE)) return;
        } catch (RuntimeException exception) {
            Log.w(TAG, "Runtime bind failed: " + packageName);
            unbind();
            return;
        }

        Log.w(TAG, "Runtime bind refused: " + packageName);
        unbind();
    }

    private void logVisibilityFailure(String reason) {
        String visibility;
        try {
            application.getPackageManager().getApplicationInfo(RuntimeProtocol.PACKAGE, 0);
            visibility = "untrusted";
        } catch (PackageManager.NameNotFoundException exception) {
            visibility = "hidden-or-absent";
        }
        Log.i(TAG, "Runtime visibility=" + visibility + ": " + packageName + " (" + reason + ")");
    }

    private void unbind() {
        Connection oldConnection = connection;
        connection = null;
        oldConnection.callback = null;
        try {
            application.unbindService(oldConnection);
        } catch (IllegalArgumentException exception) {
            // The failed bind may not have created a framework registration.
        }
    }

    private void register(Connection source, IBinder endpoint) {
        if (connection != source) return;

        try {
            // Android can reconnect automatically. Authenticate again before handing over a new callback.
            if (RuntimeProtocol.trusted(application, RuntimeProtocol.PACKAGE)) {
                ClientCallback callback = new ClientCallback(source);
                source.callback = callback;
                if (RuntimeProtocol.register(endpoint, packageName, callback)) {
                    Log.i(TAG, "Runtime registered: " + packageName);
                    return;
                }
            }
        } catch (DeadObjectException exception) {
            source.callback = null;
            // Leave the binding in place so Android can reconnect to the restarted service.
            Log.i(TAG, "Runtime died during registration: " + packageName);
            return;
        } catch (RemoteException | RuntimeException exception) {
            Log.w(TAG, "Runtime registration failed: " + packageName);
            unbind();
            return;
        }

        Log.w(TAG, "Runtime registration refused: " + packageName);
        unbind();
    }

    @Override
    public void onActivityResumed(Activity activity) {
        worker.execute(() -> bind("resume"));
    }

    @Override public void onActivityCreated(Activity activity, Bundle state) {}
    @Override public void onActivityStarted(Activity activity) {}
    @Override public void onActivityPaused(Activity activity) {}
    @Override public void onActivityStopped(Activity activity) {}
    @Override public void onActivitySaveInstanceState(Activity activity, Bundle state) {}
    @Override public void onActivityDestroyed(Activity activity) {}

    private final class Connection implements ServiceConnection {
        private volatile ClientCallback callback;

        @Override
        public void onServiceConnected(ComponentName name, IBinder service) {
            worker.execute(() -> register(this, service));
        }

        @Override
        public void onServiceDisconnected(ComponentName name) {
            worker.execute(() -> {
                if (connection != this) return;

                callback = null;
                Log.i(TAG, "Runtime disconnected: " + packageName);
            });
        }

        @Override
        public void onBindingDied(ComponentName name) {
            worker.execute(() -> {
                if (connection != this) return;

                Log.i(TAG, "Runtime binding died: " + packageName);
                unbind();
                bind("replacement");
            });
        }

        @Override
        public void onNullBinding(ComponentName name) {
            worker.execute(() -> {
                if (connection != this) return;

                Log.w(TAG, "Runtime returned no binding: " + packageName);
                unbind();
            });
        }
    }

    private final class ClientCallback extends RuntimeProtocol.Callback {
        private final Connection source;

        private ClientCallback(Connection source) {
            this.source = source;
        }

        @Override
        protected boolean ping() {
            try {
                if (!isAuthorized()) return false;

                Log.i(TAG, "Runtime ping accepted: " + packageName);
                return true;
            } catch (RuntimeException exception) {
                Log.w(TAG, "Runtime ping failed: " + packageName);
                return false;
            }
        }

        @Override
        protected boolean delay(int millis) {
            try {
                if (!isAuthorized() || !RuntimeProtocol.YOUTUBE.equals(packageName)) return false;

                VideoDelayReceiver.saveRuntimeDelay(millis);
                Log.i(TAG, "Runtime delay applied: " + packageName);
                return true;
            } catch (RuntimeException exception) {
                Log.w(TAG, "Runtime delay failed: " + packageName);
                return false;
            }
        }

        private boolean isAuthorized() {
            return RuntimeProtocol.caller(application, RuntimeProtocol.PACKAGE) && source.callback == this;
        }
    }
}
