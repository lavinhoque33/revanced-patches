// Modified by lavinhoque33, 2026-12-03.

package app.morphe.extension.shared.utils;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertSame;

import android.app.Activity;
import android.content.Context;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
@Config(manifest = Config.NONE, sdk = 28)
public class ResourceContextTest {
    @Test
    public void earlyActivityCannotBreakApplicationResourceLookup() {
        Context previousContext = Utils.context;
        Activity previousActivity = Utils.getActivity();
        boolean previousPreference = ResourceUtils.useActivityContextIfAvailable;
        var application = RuntimeEnvironment.getApplication();
        try {
            Utils.context = application;
            Activity unattached = new Activity();
            Utils.setActivity(unattached);
            ResourceUtils.useActivityContextIfAvailable = true;
            assertSame(application, ResourceUtils.getActivityOrContext());
            assertEquals(application.getString(android.R.string.ok),
                    ResourceUtils.getActivityOrContext().getString(android.R.string.ok));
            java.lang.ref.Reference.reachabilityFence(unattached);
            try (var controller = Robolectric.buildActivity(Activity.class).setup()) {
                Activity attached = controller.get();
                Utils.setActivity(attached);
                assertSame(attached, ResourceUtils.getActivityOrContext());
            }
        } finally {
            Utils.context = previousContext;
            Utils.setActivity(previousActivity);
            ResourceUtils.useActivityContextIfAvailable = previousPreference;
        }
    }
}
