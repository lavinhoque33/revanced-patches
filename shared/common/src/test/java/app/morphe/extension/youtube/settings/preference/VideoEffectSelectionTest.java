/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0.
 * Written by lavinhoque33, 2026-12-05.
 */
package app.morphe.extension.youtube.settings.preference;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import app.morphe.extension.shared.settings.SettingsMigrationTest;
import app.morphe.extension.shared.utils.Utils;
import app.morphe.extension.youtube.patches.VideoEffectsPatch;
import app.morphe.extension.youtube.settings.VideoEffectsSettings;
import app.reseam.runtime.Reseam;

@RunWith(RobolectricTestRunner.class)
@Config(manifest = Config.NONE, sdk = 28)
public class VideoEffectSelectionTest {

    private static final String CODE = "vec3 customEffect(vec2 uv) {\n    return 1.0 - pick(uv);\n}";

    @Before
    public void setUp() throws Exception {
        var app = RuntimeEnvironment.getApplication();
        SettingsMigrationTest.installSettingsAssets(app);
        Reseam.init(app);
        Utils.setContext(app);
        VideoEffectsSettings.videoEffect.reset();
        VideoEffectsSettings.videoEffectsCustom.reset();
    }

    private static void editEffect(String originalName, String newName) {
        VideoEffectEditor.saveEffect(RuntimeEnvironment.getApplication(), originalName, newName, CODE, true, () -> { });
    }

    @Test
    public void selectedEffectFollowsRenameAndDeleteSelectsOff() {
        VideoEffectEditor.selectEffect("Sharpen");
        assertEquals("Sharpen", VideoEffectsSettings.videoEffect.getValue());

        // Renamed with the new code: the name stays selected.
        editEffect("Sharpen", "Invert Test");
        assertEquals("Invert Test", VideoEffectsSettings.videoEffect.getValue());
        assertEquals(CODE, VideoEffectsPatch.findCustomEffect("Invert Test").code);

        VideoEffectEditor.deleteEffect("Invert Test");
        assertEquals("", VideoEffectsSettings.videoEffect.getValue());
    }

    @Test
    public void deletingAnotherEffectKeepsTheSelectionAndRestoreKeepsItToo() {
        VideoEffectEditor.selectEffect("Sharpen");

        VideoEffectEditor.deleteEffect("Enhance (high)");
        assertEquals("Sharpen", VideoEffectsSettings.videoEffect.getValue());

        VideoEffectEditor.restoreDefaultEffects();
        assertEquals("Sharpen", VideoEffectsSettings.videoEffect.getValue());
        assertEquals(VideoEffectsSettings.videoEffectsCustom.getDefault(),
                VideoEffectsSettings.videoEffectsCustom.getValue());
    }

    @Test
    public void restoreKeepsOffAndPutsTheDefaultEffectAfterItsPredecessor() {
        VideoEffectEditor.deleteEffect("Enhance (high)");
        assertNotEquals(VideoEffectsSettings.videoEffectsCustom.getDefault(),
                VideoEffectsSettings.videoEffectsCustom.getValue());

        VideoEffectEditor.restoreDefaultEffects();

        assertEquals("", VideoEffectsSettings.videoEffect.getValue());
        assertEquals(VideoEffectEditor.getDefaultEffects().get(1).name,
                VideoEffectsPatch.getCustomEffects().get(1).name);
    }
}
