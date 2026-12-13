/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0.
 * Written by lavinhoque33, 2026-12-13.
 * Modified by lavin33, 2026-12-04.
 */
package app.morphe.extension.shared.runtime;

import android.content.Context;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.Signature;
import android.os.Binder;
import android.os.Build;
import android.os.IBinder;
import android.os.Parcel;
import android.os.RemoteException;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

/** Compiled into both processes. No app classes or arbitrary parcelables cross the boundary. */
public final class RuntimeProtocol {
    public static final String PACKAGE = "com.lavin33.rvx.runtime";
    public static final String SERVICE = PACKAGE + ".RuntimeService";
    public static final String YOUTUBE = "com.google.android.youtube";
    public static final String MUSIC = "com.google.android.apps.youtube.music";
    public static final int VERSION = 1;

    private static final String ENDPOINT = PACKAGE + ".IEndpoint";
    private static final String CALLBACK = PACKAGE + ".ICallback";
    private static final int REGISTER = IBinder.FIRST_CALL_TRANSACTION;
    private static final int PING = REGISTER + 1;
    private static final int DELAY = REGISTER + 2;

    private RuntimeProtocol() {}

    // Pin the current signer, including Google's distinct APK v3.1 signers on Android 13+.
    @SuppressWarnings("deprecation")
    public static boolean trusted(Context context, String packageName) {
        if (!PACKAGE.equals(packageName) && !YOUTUBE.equals(packageName) && !MUSIC.equals(packageName)
                && !JamProtocol.LAYER.equals(packageName)) return false;
        try {
            PackageManager pm = context.getPackageManager();
            PackageInfo info = pm.getPackageInfo(packageName, Build.VERSION.SDK_INT >= 28
                    ? PackageManager.GET_SIGNING_CERTIFICATES : PackageManager.GET_SIGNATURES);
            if (info.sharedUserId != null || !packageName.equals(info.packageName)) return false;
            Signature[] signatures = Build.VERSION.SDK_INT >= 28
                    ? (info.signingInfo == null ? null : info.signingInfo.getApkContentsSigners()) : info.signatures;
            if (signatures == null || signatures.length != 1) return false;
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(signatures[0].toByteArray());
            StringBuilder hex = new StringBuilder(64);
            for (byte b : digest) {
                hex.append(Character.forDigit((b & 255) >>> 4, 16));
                hex.append(Character.forDigit(b & 15, 16));
            }
            String signer = hex.toString();
            switch (packageName) {
                case JamProtocol.LAYER:
                    return signer.equals("46f5e42763b17777fb527b1477ae88b3649ec6c14674d232477e70d6e7e91940");
                case PACKAGE:
                    return signer.equals("815ca9f9f250b9356a38c4e161643b9d1731a0970aadc1ea6577796c5a887147");
                case YOUTUBE:
                    return signer.equals("5aad2bee6db95d17e05a08d7d1e64c10a1511879154483916b6ae6c7fd9cb0c6")
                            || signer.equals("3d7a1223019aa39d9ea0e3436ab7c0896bfb4fb679f4de5fe7c23f326c8f994a");
                case MUSIC:
                    return signer.equals("6a2f65ec694a6a632acdcb5080912a565f903d4b8d83f0eb8e44fbdf2660d8e1")
                            || signer.equals("a2a1ad7ba7f41dfca4514e2afeb90691719af6d0fdbed4b09bbf0ed897701ceb");
                default:
                    return false;
            }
        } catch (PackageManager.NameNotFoundException | SecurityException e) {
            return false;
        } catch (NoSuchAlgorithmException e) {
            throw new AssertionError(e);
        }
    }

    /** Call on the incoming Binder thread, before dispatching work to any executor. */
    public static boolean caller(Context context, String packageName) {
        int uid = Binder.getCallingUid();
        PackageManager pm = context.getPackageManager();
        try {
            String[] packages = pm.getPackagesForUid(uid);
            return packages != null && packages.length == 1 && packages[0].equals(packageName)
                    && pm.getPackageUid(packageName, 0) == uid && trusted(context, packageName);
        } catch (PackageManager.NameNotFoundException | SecurityException e) {
            return false;
        }
    }

    public abstract static class Endpoint extends Binder {
        protected abstract boolean register(String pkg, IBinder callback);

        @Override
        protected final boolean onTransact(int code, Parcel data, Parcel reply, int flags) throws RemoteException {
            if (code != REGISTER) return super.onTransact(code, data, reply, flags);
            if (reply == null || (flags & FLAG_ONEWAY) != 0 || data.dataSize() > 1024) return false;
            data.enforceInterface(ENDPOINT);
            if (data.readInt() != VERSION) return false;
            String pkg = data.readString();
            IBinder callback = data.readStrongBinder();
            boolean ok = data.dataAvail() == 0 && callback != null && (YOUTUBE.equals(pkg) || MUSIC.equals(pkg))
                    && register(pkg, callback);
            reply.writeNoException();
            reply.writeInt(ok ? 1 : 0);
            return true;
        }
    }

    public abstract static class Callback extends Binder {
        protected abstract boolean ping();
        protected abstract boolean delay(int millis);

        @Override
        protected final boolean onTransact(int code, Parcel data, Parcel reply, int flags) throws RemoteException {
            if (code != PING && code != DELAY) return super.onTransact(code, data, reply, flags);
            if (reply == null || (flags & FLAG_ONEWAY) != 0 || data.dataSize() > 1024) return false;
            data.enforceInterface(CALLBACK);
            if (data.readInt() != VERSION) return false;
            if (data.dataAvail() != (code == DELAY ? Integer.BYTES : 0)) return false;
            boolean ok = code == PING ? ping() : delay(data.readInt());
            reply.writeNoException();
            reply.writeInt(ok ? 1 : 0);
            return true;
        }
    }

    public static boolean register(IBinder endpoint, String pkg, IBinder callback) throws RemoteException {
        return send(endpoint, REGISTER, pkg, callback, 0);
    }

    public static boolean ping(IBinder callback) throws RemoteException {
        return send(callback, PING, null, null, 0);
    }

    public static boolean delay(IBinder callback, int millis) throws RemoteException {
        return send(callback, DELAY, null, null, millis);
    }

    private static boolean send(IBinder peer, int code, String pkg, IBinder callback, int millis) throws RemoteException {
        Parcel data = Parcel.obtain();
        Parcel reply = Parcel.obtain();
        try {
            data.writeInterfaceToken(code == REGISTER ? ENDPOINT : CALLBACK);
            data.writeInt(VERSION);
            if (code == REGISTER) {
                data.writeString(pkg);
                data.writeStrongBinder(callback);
            } else if (code == DELAY) {
                data.writeInt(millis);
            }
            if (!peer.transact(code, data, reply, 0)) return false;
            reply.readException();
            return reply.readInt() == 1;
        } finally {
            reply.recycle();
            data.recycle();
        }
    }
}
