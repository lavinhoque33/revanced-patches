/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0.
 * Written by lavinhoque33, 2026-12-05.
 */
package app.morphe.extension.youtube.patches;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import app.morphe.extension.youtube.patches.VideoEffectsPatch.CustomEffect;
import app.morphe.extension.shared.settings.SettingsMigrationTest;
import app.morphe.extension.shared.utils.Utils;
import app.morphe.extension.youtube.settings.VideoEffectsSettings;
import app.reseam.runtime.Reseam;

// Robolectric provides the real android.util.Base64 that the saved effects use.
// The presets are the default of the custom effects setting, which Reseam reads from its settings schema.
@RunWith(RobolectricTestRunner.class)
@Config(manifest = Config.NONE, sdk = 28)
public class VideoEffectsPatchTest {

    private static final String SIMPLE_CODE = "vec3 customEffect(vec2 uv) {\n    return pick(uv);\n}";

    @Before
    public void setUp() throws Exception {
        var app = RuntimeEnvironment.getApplication();
        SettingsMigrationTest.installSettingsAssets(app);
        Reseam.init(app);
        Utils.setContext(app);
    }

    @Test
    public void presetsDecodeToUniquelyNamedEffectsWithTheEffectFunction() {
        List<CustomEffect> presets = VideoEffectsPatch.decodeCustomEffects(VideoEffectsSettings.videoEffectsCustom.getDefault());

        assertFalse(presets.isEmpty());
        Set<String> names = new HashSet<>();
        for (CustomEffect preset : presets) {
            assertTrue("Duplicate or empty preset name: " + preset.name,
                    !preset.name.isEmpty() && names.add(preset.name));
            assertTrue(preset.name + " has no effect function", preset.code.contains("vec3 customEffect(vec2 uv)"));
        }
    }

    @Test
    public void compressedPresetsKeepEveryEffectAndCode() {
        List<CustomEffect> presets = VideoEffectsPatch.decodeCustomEffects(VideoEffectsSettings.videoEffectsCustom.getDefault());

        String saved = VideoEffectsPatch.encodeCustomEffects(presets);
        List<CustomEffect> restored = VideoEffectsPatch.decodeCustomEffects(saved);

        // The long preset text is saved compressed, which cannot be read as an effect name.
        assertFalse(saved.startsWith(VideoEffectsPatch.CUSTOM_EFFECT_NAME_PREFIX));
        assertEquals(presets.size(), restored.size());
        for (int i = 0; i < presets.size(); i++) {
            assertEquals(presets.get(i).name, restored.get(i).name);
            assertEquals(presets.get(i).code, restored.get(i).code);
        }
    }

    @Test
    public void shortEffectIsSavedAsReadableText() {
        List<CustomEffect> effects = new ArrayList<>();
        effects.add(new CustomEffect("Plain", SIMPLE_CODE));

        String saved = VideoEffectsPatch.encodeCustomEffects(effects);

        assertTrue(saved.startsWith("@Plain\n"));
        List<CustomEffect> restored = VideoEffectsPatch.decodeCustomEffects(saved);
        assertEquals(1, restored.size());
        assertEquals("Plain", restored.get(0).name);
        assertEquals(SIMPLE_CODE, restored.get(0).code);
    }

    @Test
    public void codeLineStartingWithTheNamePrefixDoesNotSplitTheEffect() {
        List<CustomEffect> effects = new ArrayList<>();
        effects.add(new CustomEffect("First", "// notes\n@looks like a name\n" + SIMPLE_CODE));
        effects.add(new CustomEffect("Second", SIMPLE_CODE));

        List<CustomEffect> restored = VideoEffectsPatch.decodeCustomEffects(
                VideoEffectsPatch.encodeCustomEffects(effects));

        assertEquals(2, restored.size());
        assertEquals("First", restored.get(0).name);
        assertTrue(restored.get(0).code.contains("@looks like a name"));
        assertEquals("Second", restored.get(1).name);
    }

    @Test
    public void emptySettingHasNoEffects() {
        assertTrue(VideoEffectsPatch.decodeCustomEffects("").isEmpty());
    }

    @Test
    public void unclosedBlockOrCommentIsCutOffCode() {
        assertTrue(VideoEffectsPatch.isCustomEffectCodeCutOff("vec3 customEffect(vec2 uv) {\n  return pick(uv);"));
        assertTrue(VideoEffectsPatch.isCustomEffectCodeCutOff(SIMPLE_CODE + "\n/* never closed"));
    }

    @Test
    public void closedCodeAndBracesInCommentsAreNotCutOffCode() {
        assertFalse(VideoEffectsPatch.isCustomEffectCodeCutOff(SIMPLE_CODE));
        assertFalse(VideoEffectsPatch.isCustomEffectCodeCutOff("// {\n" + SIMPLE_CODE + "\n/* { */"));
    }

    @Test
    public void templateInstructionsAreRemovedAndTheCodeKept() {
        String code = VideoEffectsPatch.removeCustomEffectInstructions(VideoEffectsPatch.CUSTOM_EFFECT_TEMPLATE);

        assertTrue(code.contains("vec3 customEffect(vec2 uv)"));
        assertFalse(VideoEffectsPatch.CUSTOM_EFFECT_TEMPLATE.equals(code));
        // Code the user wrote is not changed.
        assertEquals(SIMPLE_CODE, VideoEffectsPatch.removeCustomEffectInstructions("  " + SIMPLE_CODE + "\n"));
    }

    @Test
    public void glRendererIsUsedWhenAnEffectIsSelectedEvenIfTheAppDoesNotAskForIt() {
        // The app does not ask for the renderer while it has no video yet, as for the first video of the app.
        VideoEffectsSettings.videoEffect.setValue("");
        assertFalse(VideoEffectsPatch.useGlVideoRenderer(false));
        assertTrue(VideoEffectsPatch.useGlVideoRenderer(true));

        VideoEffectsSettings.videoEffect.setValue("Black and white");
        assertTrue(VideoEffectsPatch.useGlVideoRenderer(false));
        assertTrue(VideoEffectsPatch.useGlVideoRenderer(true));
    }
}
