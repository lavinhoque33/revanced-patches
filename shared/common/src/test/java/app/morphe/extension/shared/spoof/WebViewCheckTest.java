/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0.
 * Modified by lavinhoque33, 2026-12-03.
 * Written by lavinhoque33, 2026-11-13.
 */
package app.morphe.extension.shared.spoof;

import static org.junit.Assert.assertEquals;

import android.content.pm.PackageInfo;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
@Config(manifest = Config.NONE, sdk = 28)
public class WebViewCheckTest {

    private static WebViewCheck.WebViewStatus status(String version) {
        PackageInfo info = version == null ? null : new PackageInfo();
        if (info != null) info.versionName = version;
        return WebViewCheck.getStatus(info);
    }

    @Test
    public void warnsOnlyForMissingOrKnownOutdatedProviders() {
        assertEquals(WebViewCheck.WebViewStatus.MISSING, status(null));
        assertEquals(WebViewCheck.WebViewStatus.OUTDATED, status("129.0.1"));
        assertEquals(WebViewCheck.WebViewStatus.OK, status("130.0.1"));
        assertEquals(WebViewCheck.WebViewStatus.OK, status("145.0.1"));
        assertEquals(WebViewCheck.WebViewStatus.OK, status("vendor-version"));
        assertEquals(WebViewCheck.WebViewStatus.OK, status("99999999999999999.0"));
    }
}
