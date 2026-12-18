/*
 * Copyright (C) 2026 lavin33
 * Licensed under the GNU General Public License v3.0.
 * Written by lavin33, 2026-12-04.
 */

package app.morphe.patches.music.utils.settings

import app.morphe.extension.music.settings.PreferenceIcons
import app.morphe.extension.shared.settings.RuntimeSettings
import org.junit.Assert.assertNotNull
import org.junit.Test

/** The strings of a setting are named after its property, and the icons patch shows only the keys of its map. */
class RuntimeSettingsTest {
    @Test
    fun theRuntimeStatusRowHasItsStringsAndItsIcon() {
        val status = RuntimeSettings.runtimeStatus

        assertNotNull("title: needs the runtime_status string", status.title)
        assertNotNull("summary: needs the runtime_status_summary string", status.summary)
        assertNotNull(PreferenceIcons.icon(status.key))
    }
}
