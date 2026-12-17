/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0.
 * Written by lavin33, 2026-12-04
 */

@file:Suppress("INVISIBLE_REFERENCE", "INVISIBLE_MEMBER")

package app.morphe.extension.shared.settings

import app.reseam.runtime.Appearance
import app.reseam.runtime.Reseam
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertSame
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(manifest = Config.NONE, sdk = [28])
class SettingsSearchLanguageTest {
    @Test
    fun indexFollowsTheLanguagePickedInTheSettings() {
        val context = RuntimeEnvironment.getApplication()
        SettingsMigrationTest.installSettingsAssets(context)
        Reseam.init(context)
        val bundle = Reseam.bundle("rvx-lavin")
        val previous = Appearance.language
        try {
            Appearance.language = "en"
            val english = SettingsSearchIndex.of(bundle)
            assertSame(english, SettingsSearchIndex.of(bundle))

            // The picked language is kept apart from the device locales, so the texts change under the same cache.
            Appearance.language = "de"
            val german = SettingsSearchIndex.of(bundle)
            assertNotSame(english, german)
            assertSame(german, SettingsSearchIndex.of(bundle))
        } finally {
            Appearance.language = previous
        }
    }
}
