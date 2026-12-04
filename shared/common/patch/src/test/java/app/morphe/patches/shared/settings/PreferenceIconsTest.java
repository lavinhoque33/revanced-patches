// Modified by lavinhoque33, 2026-12-04
package app.morphe.patches.shared.settings;

import org.junit.Test;

import java.util.Map;
import java.util.Set;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

public class PreferenceIconsTest {
    @Test
    public void missingTargetAtEndOfAliasChainHasNoArtwork() {
        assertNull(resolve("lyrics_force_center", Map.of(
                "lyrics_force_center", "lyrics_text_scale",
                "lyrics_text_scale", "morphe_music_lyrics_text_size")));
    }

    @Test
    public void relativePathIsArtworkButAnUndeclaredSettingKeyIsNot() {
        var definitions = Map.of("lyrics_icon", "lyrics_relative", "lyrics_relative", "m1 2h3v4z");
        assertEquals("lyrics_relative", resolve("lyrics_icon", definitions));
        assertNull(resolve("lyrics_icon", Map.of("lyrics_icon", "morphe_music_lyrics_text_size")));
    }

    private static String resolve(String key, Map<String, String> definitions) {
        return PreferenceIconPathsKt.resolvePreferenceIconKey(definitions, key, Set.of());
    }
}
