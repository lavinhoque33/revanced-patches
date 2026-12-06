/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches/pull/4439
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to this code.
 * Modified by lavinhoque33, 2026-12-05.
 */

package app.morphe.extension.music.patches.lyrics;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import org.junit.Before;
import org.junit.Test;

import java.util.Arrays;
import java.util.List;
import java.util.regex.Pattern;

import app.morphe.extension.music.settings.LyricsSettings;

/**
 * The default lyrics filter settings. Their values are what a fresh install filters with, so they have to
 * stay usable regexes that still do what the filter relies on.
 */
public class LyricsFilterDefaultsTest {

    @Before
    public void setUp() {
        LyricsTestEnv.bootstrap();
    }

    @Test
    public void customRegexHasDefaultValue() {
        String value = LyricsSettings.lyricsCustomRegex.getValue();
        assertNotNull(value);
        assertFalse(value.isEmpty());
    }

    @Test
    public void textFilterHasDefaultValue() {
        String value = LyricsSettings.lyricsTextFilter.getValue();
        assertNotNull(value);
        assertFalse(value.isEmpty());
    }

    @Test
    public void creditLineRegexHasDefaultValue() {
        String value = LyricsSettings.lyricsCreditLineRegex.getValue();
        assertNotNull(value);
        assertFalse(value.isEmpty());
    }

    @Test
    public void customRegexStripsTheNoiseOfATitle() {
        Pattern pattern = Pattern.compile(LyricsSettings.lyricsCustomRegex.getValue());

        assertEquals("Song", pattern.matcher("Song (Official Video)").replaceAll(""));
        assertEquals("Song", pattern.matcher("Song [Remastered 2011]").replaceAll(""));
        assertEquals("Song", pattern.matcher("Song - Topic").replaceAll(""));
        assertEquals("Song", pattern.matcher("Song【插曲】").replaceAll(""));
        assertEquals("Song (Live)", pattern.matcher("Song (Live)").replaceAll(""));
    }

    @Test
    public void textFilterMatchesAWholeCreditLine() {
        Pattern pattern = Pattern.compile(LyricsSettings.lyricsTextFilter.getValue());

        assertTrue(pattern.matcher("本字幕由TME AI技术生成").matches());
        assertTrue(pattern.matcher("此歌曲为没有填词的纯音乐").matches());
        assertFalse(pattern.matcher("Hello darkness, my old friend").matches());
    }

    @Test
    public void creditLineRegexListsTheCommonCreditLabels() {
        List<String> labels = Arrays.asList(LyricsSettings.lyricsCreditLineRegex.getValue().split(","));

        assertTrue(labels.contains("Composer"));
        assertTrue(labels.contains("Lyricist"));
        assertTrue(labels.contains("Producer"));
        assertFalse(labels.contains(""));
    }
}
