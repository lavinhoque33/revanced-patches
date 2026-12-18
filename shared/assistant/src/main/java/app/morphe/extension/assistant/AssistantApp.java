/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0.
 * Modified by lavin33, 2026-12-04
 */

package app.morphe.extension.assistant;

import android.content.Context;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** What the assistant needs to know about the app whose settings it searches. */
final class AssistantApp {
    private static final String MUSIC_ACTIVITY = "com.google.android.apps.youtube.music.activities.MusicActivity";

    final String name;
    final String inputHintName;
    /** Pages whose settings change how the app looks. */
    final Set<String> lookScreenKeys;
    final List<String> extraAppWords;
    final List<String> extraStopWords;

    private AssistantApp(String name, String inputHintName, Set<String> lookScreenKeys, List<String> extraAppWords,
                         List<String> extraStopWords) {
        this.name = name;
        this.inputHintName = inputHintName;
        this.lookScreenKeys = Collections.unmodifiableSet(lookScreenKeys);
        this.extraAppWords = Collections.unmodifiableList(extraAppWords);
        this.extraStopWords = Collections.unmodifiableList(extraStopWords);
    }

    private static final AssistantApp YOUTUBE = new AssistantApp("YouTube", "settings_assistant_hint_youtube",
            new HashSet<>(Arrays.asList(
                    "revanced_preference_screen_general",
                    "revanced_preference_screen_navigation_bar",
                    "revanced_preference_screen_feed",
                    "revanced_preference_screen_player"
            )),
            Arrays.asList(
                    "youtube", "video", "videos", "short", "shorts", "player", "playback",
                    "quality", "subtitle", "subtitles", "caption", "captions", "channel",
                    "playlist", "comment", "feed", "sponsor", "dislike", "thumbnail",
                    "title", "miniplayer", "seekbar", "gesture", "swipe", "discord"
            ),
            Collections.singletonList("youtube"));

    private static final AssistantApp MUSIC = new AssistantApp("YouTube Music", "settings_assistant_hint_music",
            new HashSet<>(Arrays.asList(
                    "revanced_preference_screen_general",
                    "revanced_preference_screen_action_bar",
                    "revanced_preference_screen_navigation",
                    "revanced_preference_screen_feed"
            )),
            Arrays.asList(
                    "music", "song", "songs", "album", "artist", "playlist", "lyrics",
                    "player", "playback", "quality", "video", "sponsor", "dislike",
                    "scrobbling", "discord", "feed", "tab", "ads"
            ),
            Arrays.asList("youtube", "music"));

    static AssistantApp of(Context context) {
        try {
            Class.forName(MUSIC_ACTIVITY, false, context.getClassLoader());
            return MUSIC;
        } catch (ClassNotFoundException ex) {
            return YOUTUBE;
        }
    }
}
