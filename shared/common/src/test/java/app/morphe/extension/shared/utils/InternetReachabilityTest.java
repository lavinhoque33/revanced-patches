// Modified by lavinhoque33, 2026-12-04.

package app.morphe.extension.shared.utils;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;
import static org.robolectric.util.ReflectionHelpers.getStaticField;
import static org.robolectric.util.ReflectionHelpers.setStaticField;

import android.net.ConnectivityManager;
import android.net.NetworkCapabilities;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowNetworkCapabilities;

@RunWith(RobolectricTestRunner.class)
@Config(manifest = Config.NONE, sdk = 28)
public class InternetReachabilityTest {
    @Test
    public void activeNetworkMustValidateBeforeSpoofCanFetchAgain() {
        var app = RuntimeEnvironment.getApplication();
        var manager = app.getSystemService(ConnectivityManager.class);
        var active = manager.getActiveNetwork();
        var previousContext = getStaticField(Utils.class, "context");
        var previousCapabilities = manager.getNetworkCapabilities(active);
        setStaticField(Utils.class, "context", app);
        try {
            var unvalidated = ShadowNetworkCapabilities.newInstance();
            shadowOf(unvalidated).addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET);
            shadowOf(manager).setNetworkCapabilities(active, unvalidated);
            assertFalse(Utils.isInternetReachable());

            var validated = ShadowNetworkCapabilities.newInstance();
            shadowOf(validated).addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET);
            shadowOf(validated).addCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED);
            shadowOf(manager).setNetworkCapabilities(active, validated);
            assertTrue(Utils.isInternetReachable());

            shadowOf(manager).setNetworkCapabilities(active, unvalidated);
            assertFalse(Utils.isInternetReachable());
        } finally {
            shadowOf(manager).setNetworkCapabilities(active, previousCapabilities);
            setStaticField(Utils.class, "context", previousContext);
        }
    }
}
