/*
 * Copyright (C) 2026 lavin33
 * Licensed under the GNU General Public License v3.0.
 * Written by lavin33, 2026-12-04.
 */

package app.morphe.patches.youtube.utils.settings

import app.morphe.extension.shared.settings.BaseAppSettings
import app.morphe.extension.shared.settings.RuntimeSettings
import app.morphe.extension.youtube.settings.PreferenceIcons
import org.junit.Assert.assertNotNull
import org.junit.Test

/**
 * A row without a title string is dropped from the settings pages, so a row the layouts place still never shows.
 * The strings of a setting are named after its property, as `runtime_status` for `runtimeStatus`, not after its key.
 */
class RuntimeSettingsTest {
    @Test
    fun theRuntimeStatusRowHasATitleASummaryAndAnIcon() {
        val status = RuntimeSettings.runtimeStatus

        assertNotNull("title: needs the runtime_status string", status.title)
        assertNotNull("summary: needs the runtime_status_summary string", status.summary)
        assertNotNull("icon", status.icon)
    }

    @Test
    fun theDefaultAppRowKeepsItsStringsLikeTheRuntimeRow() {
        assertNotNull(BaseAppSettings.defaultAppSettings.title)
        assertNotNull(BaseAppSettings.defaultAppSettings.summary)
    }

    @Test
    fun theVisualIconsPatchKnowsTheRuntimeRow() {
        // The icons patch shows only the rows whose key is in the icon map.
        assertNotNull(PreferenceIcons.icon(RuntimeSettings.runtimeStatus.key))
    }
}
