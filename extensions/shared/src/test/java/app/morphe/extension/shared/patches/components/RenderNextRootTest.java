/*
 * Copyright (C) 2026 lavin33
 * Licensed under the GNU General Public License v3.0 or later.
 * Written by lavin33, 2026-12-22.
 */
package app.morphe.extension.shared.patches.components;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;

import android.content.pm.PackageInfo;

import com.google.protobuf.ByteString;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;

import app.morphe.extension.shared.utils.Utils;
import app.morphe.extension.youtube.innertube.FeedCardLayoutOuterClass.Element;
import app.morphe.extension.youtube.innertube.FeedCardLayoutOuterClass.ElementIdentifierProperties;
import app.morphe.extension.youtube.innertube.FeedCardLayoutOuterClass.ElementProperties;

@RunWith(RobolectricTestRunner.class)
@Config(manifest = Config.NONE, sdk = 28)
public class RenderNextRootTest {
    private static final String ROOT = "video_metadata.e-wb|888e0b462bd24706";
    private static final ByteString ELEMENT = Element.newBuilder().setProperties(ElementProperties.newBuilder()
            .setIdentifierProperties(ElementIdentifierProperties.newBuilder().setIdentifier(ROOT))).build().toByteString();
    private static final ByteString ENABLED = ByteString.copyFrom(new byte[]{120, 1});

    @Before
    public void setUp() {
        var app = RuntimeEnvironment.getApplication();
        PackageInfo info = new PackageInfo();
        info.packageName = app.getPackageName();
        info.applicationInfo = app.getApplicationInfo();
        info.versionName = "21.49.128";
        Shadows.shadowOf(app.getPackageManager()).installPackage(info);
        Utils.setContext(app);
    }

    @Test
    public void templateWithNoInlineCssKeepsItsRendererInEitherFieldOrder() throws Exception {
        for (ByteString wire : new ByteString[]{ELEMENT.concat(ENABLED), ENABLED.concat(ELEMENT)}) {
            byte[] bytes = wire.toByteArray();
            assertEquals(ROOT, LithoFilterPatch.renderNextIdentifier(bytes));
            assertSame(bytes, LithoFilterPatch.filterRenderNextRoot(bytes));
        }
    }

    @Test
    public void nestedOrDisabledFlagDoesNotSwitchALithoItem() throws Exception {
        ByteString nested = ByteString.copyFrom(new byte[]{10, 2, 120, 1});
        assertNull(LithoFilterPatch.renderNextIdentifier(nested.concat(ELEMENT).toByteArray()));
        assertNull(LithoFilterPatch.renderNextIdentifier(ELEMENT.concat(ByteString.copyFrom(new byte[]{120, 0}))
                .toByteArray()));
        byte[] truncated = {120, 1, 18, 10, 1};
        assertSame(truncated, LithoFilterPatch.filterRenderNextRoot(truncated));
    }
}
