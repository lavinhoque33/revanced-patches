/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0.
 * Written by lavin33, 2026-12-04.
 * Modified by lavin33, 2026-12-04.
 */
package app.morphe.extension.music.patches.downloads;

import java.util.ArrayList;
import java.util.List;

/**
 * What the stream clients said about one video while its copy was searched, so that a video that no client can give
 * is told apart from one that could not be reached. A client that answers with no direct url (a SABR-only answer) or
 * no stream this device can play is a definite no: asking again later changes nothing, so the song keeps its audio
 * copy and the list is not left unfinished for it. A client that failed or gave no answer may succeed next time.
 */
final class VideoSearchReport {
    private final List<String> notes = new ArrayList<>();
    private boolean uncertain;

    /** The client answered and has nothing to download for this video. */
    void declined(String client, String why) {
        notes.add(client + ": " + why);
    }

    /** The client did not answer or failed: the video may be available to a later try. */
    void failed(String client, String why) {
        uncertain = true;
        notes.add(client + ": " + why);
    }

    /** Every client that was asked answered with a definite no. */
    boolean definitelyUnavailable() {
        return !uncertain;
    }

    /** The reason for the log, one entry per client. */
    String reason() {
        return notes.isEmpty() ? "no stream client could be asked" : String.join("; ", notes);
    }
}
