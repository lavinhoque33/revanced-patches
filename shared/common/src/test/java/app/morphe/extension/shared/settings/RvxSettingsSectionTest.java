/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0.
 * Written by lavinhoque33, 2026-12-05.
 * Modified by lavin33, 2026-12-04
 */

package app.morphe.extension.shared.settings;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;

import java.util.List;

import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import app.reseam.runtime.PageContentsKt;
import app.reseam.runtime.PageRow;
import app.reseam.runtime.Reseam;
import app.reseam.runtime.RowGroup;
import app.reseam.runtime.SettingsSchema;

@RunWith(RobolectricTestRunner.class)
@Config(manifest = Config.NONE, sdk = {26, 34})
public class RvxSettingsSectionTest {
    @Test
    public void leadingLinksHaveChaptersWithoutChangingNavigationPaths() throws Exception {
        var context = RuntimeEnvironment.getApplication();
        SettingsMigrationTest.installSettingsAssets(context);
        Reseam.init(context);
        var bundle = Reseam.bundle("rvx-lavin");
        var schema = new SettingsSchema(new JSONObject("""
                {
                  "bundle": {"name": "rvx-lavin"}, "engine": "1.6.0", "stored": [], "sections": [],
                  "pages": [
                    {"id":"ads", "title":{"text":"Ads"}, "heading":{"text":"Content"}},
                    {"id":"feed", "title":{"text":"Feed"}, "heading":{"text":"Content"}},
                    {"id":"captions", "title":{"text":"Captions"}, "heading":{"text":"Video playback"}},
                    {"id":"extra", "title":{"text":"Other"}},
                    {"id":"bilingual", "parent":"captions", "title":{"text":"Bilingual"}}
                  ]
                }
                """));
        List<RowGroup> nativeGroups = PageContentsKt.pageContents(schema, "");
        var groups = RvxSettingsSectionsUi.groupRootLinks(nativeGroups, bundle, "");

        assertEquals(3, groups.size());
        var first = (RowGroup) groups.get(0);
        var second = (RowGroup) groups.get(1);
        var extra = (RowGroup) groups.get(2);
        assertEquals("Content", first.getTitle().resolve(bundle.name).toString());
        assertEquals(2, first.getRows().size());
        assertSame(nativeGroups.get(0).getRows().get(1), first.getRows().get(1));
        assertEquals("Video playback", second.getTitle().resolve(bundle.name).toString());
        assertEquals("captions", ((PageRow.Link) second.getRows().get(0)).getPage().getId());
        assertNull(extra.getTitle());
        assertEquals("Captions › Bilingual", schema.path("bilingual", bundle.name));
    }
}
