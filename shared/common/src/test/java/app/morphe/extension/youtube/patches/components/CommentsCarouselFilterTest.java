/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0 or later.
 * Modified by lavinhoque33, 2026-12-04
 * Written by lavinhoque33, 2026-11-17.
 */
package app.morphe.extension.youtube.patches.components;

import app.morphe.extension.youtube.settings.PlayerCommentsSettings;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import android.content.pm.PackageInfo;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;

import java.lang.reflect.Field;
import java.util.List;

import app.morphe.extension.shared.settings.SettingsMigrationTest;
import app.morphe.extension.shared.utils.Utils;
import app.reseam.runtime.Reseam;
import app.morphe.extension.youtube.innertube.NextResponseOuterClass.*;

@RunWith(RobolectricTestRunner.class)
@Config(manifest = Config.NONE, sdk = 28)
public class CommentsCarouselFilterTest {
    @Before
    public void setUp() throws Exception {
        var application = RuntimeEnvironment.getApplication();
        SettingsMigrationTest.installSettingsAssets(application);
        Reseam.init(application);
        PackageInfo packageInfo = new PackageInfo();
        packageInfo.packageName = application.getPackageName();
        packageInfo.versionName = "21.39.525";
        packageInfo.applicationInfo = application.getApplicationInfo();
        Shadows.shadowOf(application.getPackageManager()).installPackage(packageInfo);

        Field context = Utils.class.getDeclaredField("context");
        context.setAccessible(true);
        context.set(null, application);
        PlayerCommentsSettings.hideCommentsCarousel.setValue(true);
    }

    private static byte[] carousel(String... titles) {
        Data.Builder data = Data.newBuilder();
        for (String title : titles) {
            data.addCarouselTitleDatas(CarouselTitleDatas.newBuilder().setTitle(title));
            data.addCarouselItemDatas(CarouselItemDatas.getDefaultInstance());
        }

        return NewElement.newBuilder()
                .setProperties(Properties.newBuilder().setIdentifierProperties(
                        IdentifierProperties.newBuilder().setIdentifier("video_metadata_carousel.eml")))
                .setType(Type.newBuilder().setComponentType(ComponentType.newBuilder().setModel(
                        Model.newBuilder().setVideoMetadataCarouselModel(
                                VideoMetadataCarouselModel.newBuilder().setData(data)))))
                .build().toByteArray();
    }

    private static void assertTitles(byte[] bytes, String... titles) throws Exception {
        Data data = NewElement.parseFrom(bytes).getType().getComponentType().getModel()
                .getVideoMetadataCarouselModel().getData();
        assertEquals(List.of(titles), data.getCarouselTitleDatasList().stream()
                .map(CarouselTitleDatas::getTitle).toList());
        assertEquals(titles.length, data.getCarouselItemDatasCount());
    }

    @Test
    public void defaultSubstringPreservesSavedListAndCase() throws Exception {
        assertTrue(PlayerCommentsSettings.hideCommentsCarouselFilterType.getValue());
        String savedList = "community\n\nAsk";
        PlayerCommentsSettings.hideCommentsCarouselFilterStrings.setValue(savedList);

        byte[] filtered = CommentsFilter.onCommentsLoaded(carousel(
                "community", "Join the community", "Community", "Ask", "Ask more", "Hype"));

        assertTitles(filtered, "Community", "Hype");
        assertEquals(savedList, PlayerCommentsSettings.hideCommentsCarouselFilterStrings.getValue());
    }

    @Test
    public void exactMatchKeepsSubstringsAndWhitespace() throws Exception {
        PlayerCommentsSettings.hideCommentsCarouselFilterType.setValue(false);
        PlayerCommentsSettings.hideCommentsCarouselFilterStrings.setValue("community\n\nAsk ");

        assertTitles(CommentsFilter.onCommentsLoaded(carousel(
                "community", "Join the community", "Community", "Ask", "Ask ")),
                "Join the community", "Community", "Ask");
    }

    @Test
    public void disabledOrBlankFilterReturnsOriginalBytes() {
        byte[] bytes = carousel("Ask");
        PlayerCommentsSettings.hideCommentsCarouselFilterStrings.setValue("\n ");
        assertSame(bytes, CommentsFilter.onCommentsLoaded(bytes));

        PlayerCommentsSettings.hideCommentsCarouselFilterStrings.setValue("Ask");
        PlayerCommentsSettings.hideCommentsCarousel.setValue(false);
        assertSame(bytes, CommentsFilter.onCommentsLoaded(bytes));
    }
}
