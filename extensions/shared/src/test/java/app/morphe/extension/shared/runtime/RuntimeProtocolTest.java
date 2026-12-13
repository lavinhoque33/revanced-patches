/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0.
 * Written by lavinhoque33, 2026-12-13.
 * Modified by lavin33, 2026-12-04.
 */
package app.morphe.extension.shared.runtime;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.os.IBinder;
import android.os.Parcel;
import android.os.RemoteException;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
@Config(manifest = Config.NONE, sdk = 28)
public class RuntimeProtocolTest {
    private int applied;
    private IBinder connected;
    private final RuntimeProtocol.Callback callback = new RuntimeProtocol.Callback() {
        @Override protected boolean ping() { return true; }

        @Override protected boolean delay(int millis) {
            applied = millis;
            return false;
        }
    };
    private final RuntimeProtocol.Endpoint endpoint = new RuntimeProtocol.Endpoint() {
        @Override protected boolean register(String pkg, IBinder peer) {
            connected = peer;
            return true;
        }
    };

    @Test
    public void invalidRegistrationCannotDisplaceExistingCallback() throws RemoteException {
        assertTrue(RuntimeProtocol.register(endpoint, RuntimeProtocol.YOUTUBE, callback));
        assertFalse(RuntimeProtocol.register(endpoint, "other.app", endpoint));
        assertFalse(RuntimeProtocol.register(endpoint, RuntimeProtocol.MUSIC, null));
        assertTrue(RuntimeProtocol.ping(connected));
        assertFalse(RuntimeProtocol.delay(connected, -125));
        assertEquals(-125, applied);
    }

    @Test
    public void wrongVersionOrExtraDataCannotChangeDelay() throws RemoteException {
        for (int version : new int[]{RuntimeProtocol.VERSION, RuntimeProtocol.VERSION + 1}) {
            Parcel request = Parcel.obtain();
            Parcel reply = Parcel.obtain();
            try {
                request.writeInterfaceToken(RuntimeProtocol.PACKAGE + ".ICallback");
                request.writeInt(version);
                request.writeInt(-250);
                if (version == RuntimeProtocol.VERSION) request.writeInt(0);
                assertFalse(callback.transact(IBinder.FIRST_CALL_TRANSACTION + 2, request, reply, 0));
                assertEquals(0, applied);
            } finally {
                reply.recycle();
                request.recycle();
            }
        }
    }

    @Test
    public void ordinaryApplicationCannotClaimPlayOrRuntimeIdentity() {
        for (String pkg : new String[]{RuntimeProtocol.PACKAGE, RuntimeProtocol.YOUTUBE, RuntimeProtocol.MUSIC}) {
            assertFalse(RuntimeProtocol.caller(RuntimeEnvironment.getApplication(), pkg));
        }
    }
}
