/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0.
 * Modified by lavinhoque33, 2026-11-28.
 * Written by lavinhoque33, 2026-11-11.
 */
package app.morphe.extension.music.patches.downloads;

import androidx.annotation.Nullable;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Function;

import app.morphe.extension.shared.innertube.PlayerResponseOuterClass.Format;

/**
 * Lazy client search with source-tier ranking and the unused formats retained for rejected-URL fallback. Every
 * source is a network request, so the search asks the stop signal before each one and ends as soon as it is true.
 */
final class DownloadCandidates<T> {
    private final Iterator<List<T>> sources;
    private final Function<T, Format> formatOf;
    private final DownloadQuality quality;
    private final BooleanSupplier stopped;
    private final List<T> pending = new ArrayList<>();

    DownloadCandidates(Iterator<List<T>> sources, Function<T, Format> formatOf, DownloadQuality quality,
                       BooleanSupplier stopped) {
        this.sources = sources;
        this.formatOf = formatOf;
        this.quality = quality;
        this.stopped = stopped;
    }

    /** @return the next candidate, or null when there is none left or {@code stopped} is true */
    @Nullable
    T next() {
        while (true) {
            if (stopped.getAsBoolean()) return null;

            int best = -1;
            for (int index = 0; index < pending.size(); index++) {
                T candidate = pending.get(index);
                if (candidate != null && (best < 0 || DownloadFormats.compare(
                        formatOf.apply(candidate), formatOf.apply(pending.get(best)), quality) > 0)) best = index;
            }
            if (best >= 0 && (!sources.hasNext()
                    || DownloadFormats.isTopChoice(formatOf.apply(pending.get(best)), quality))) {
                // Null slots retain arrival order for equal choices without shifting or copying the remaining items.
                return pending.set(best, null);
            }
            if (!sources.hasNext()) return null;

            pending.addAll(sources.next());
        }
    }
}
