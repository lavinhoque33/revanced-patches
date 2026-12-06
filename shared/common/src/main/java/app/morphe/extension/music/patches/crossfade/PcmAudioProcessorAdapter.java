/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0 or later.
 * Written by lavinhoque33, 2026-11-12.
 * Modified by lavinhoque33, 2026-12-04.
 */
package app.morphe.extension.music.patches.crossfade;

import app.reseam.runtime.Export;

/** The patch supplies the target app's embedded AudioProcessor interface and delegates. */
@Export
@SuppressWarnings("unused")
public final class PcmAudioProcessorAdapter {
    @Export
    public final Object state = PcmFadeBridge.create();

    public PcmAudioProcessorAdapter() {}
}
