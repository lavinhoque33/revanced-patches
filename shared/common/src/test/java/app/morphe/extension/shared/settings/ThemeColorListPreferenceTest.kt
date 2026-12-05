/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0.
 * Modified by lavinhoque33, 2026-12-04.
 */
package app.morphe.extension.shared.settings

import android.content.Context
import android.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(manifest = Config.NONE, sdk = [28])
class ThemeColorListPreferenceTest {
    private fun swatch(value: String, music: Boolean, key: String = "morphe_dark_theme"): Int {
        val context: Context = RuntimeEnvironment.getApplication()
        return AppearancePreviews.themeSwatch(context, key, value, music, 1, Color.GRAY).color!!.defaultColor
    }

    @Test
    fun stockAndBlackKeepDistinctSwatches() {
        for (music in listOf(false, true)) {
            assertEquals(0xFF0F0F0F.toInt(), swatch("stock", music))
            assertEquals(Color.BLACK, swatch("amoled_black", music))
        }
    }

    @Test
    fun musicLightUsesTheSamePaleColorAsTheAppChrome() {
        assertEquals(0xFFF8F9FA.toInt(), swatch("light", music = true))
    }

    @Test
    fun youtubeLightSelectorUsesItsOwnPalette() {
        assertEquals(0xFFFFE9AA.toInt(), swatch("pale_yellow", music = false, key = "morphe_light_theme"))
    }

    private fun themeOptions(key: String): List<String> {
        val options = listOf("stock", "amoled_black", "custom").map { value ->
            object : AppearancePreviews.Option {
                override fun patch_previewValue() = value
            }
        }
        return AppearancePreviews.visibleThemeOptions(key, options)
            .map { (it as AppearancePreviews.Option).patch_previewValue() }
    }

    @Test
    fun arbitraryColorsAreNotOfferedBeforeAndroid11() {
        assertEquals(listOf("stock", "amoled_black"), themeOptions("morphe_dark_theme"))
        assertEquals(listOf("stock", "amoled_black"), themeOptions("morphe_light_theme"))
        assertEquals(listOf("stock", "amoled_black", "custom"), themeOptions("unrelated"))
    }

    @Test
    @Config(sdk = [30])
    fun arbitraryColorsAreOfferedOnAndroid11() {
        assertEquals(listOf("stock", "amoled_black", "custom"), themeOptions("morphe_light_theme"))
    }
}
