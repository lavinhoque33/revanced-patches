/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0 or later.
 * Written by lavinhoque33, 2026-12-05.
 */
package app.morphe.extension.youtube.swipecontrols.controller

import android.app.Activity
import android.content.res.Resources
import android.os.Bundle
import android.os.Looper
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.widget.FrameLayout
import app.morphe.extension.shared.settings.SettingValues
import app.morphe.extension.shared.settings.SettingsMigrationTest
import app.morphe.extension.shared.utils.Utils
import app.morphe.extension.youtube.settings.RowAvailability
import app.morphe.extension.youtube.settings.SwipeControlsSettings
import app.morphe.extension.youtube.shared.PlayerType
import app.morphe.extension.youtube.swipecontrols.SwipeControlsConfigurationProvider
import app.morphe.extension.youtube.swipecontrols.SwipeControlsConfigurationProvider.SwipeZoneAction
import app.morphe.extension.youtube.swipecontrols.controller.gesture.core.SwipeDetector.SwipeDirection
import app.morphe.extension.youtube.swipecontrols.misc.Point
import app.morphe.extension.youtube.swipecontrols.misc.Rectangle
import app.reseam.runtime.Reseam
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.util.ReflectionHelpers

/**
 * The portrait watch player takes a swipe only from inside the player, and a vertical swipe only from a side zone.
 *
 * The geometry is the one of the Stage 3 device round: a 1080x2400 screen at 420 dpi, the player at y 128 to 736,
 * the default zones (left brightness, right volume, top seek, bottom speed) and 20 percent zone sizes. There the
 * safe player area is x 52 to 1027 and y 170 to 673, so the left zone ends at x 247 and the bottom strip starts at
 * y 573.
 */
@RunWith(RobolectricTestRunner::class)
@Config(manifest = Config.NONE, sdk = [34], qualifiers = "w411dp-h914dp-420dpi")
class SwipeZonesControllerTest {
    private lateinit var host: ZoneHost
    private lateinit var controls: FrameLayout
    private lateinit var config: SwipeControlsConfigurationProvider
    private lateinit var zones: SwipeZonesController

    /** An activity whose resources know the player overlay id, as the patched app's resource table does. */
    class ZoneHost : Activity() {
        private var resourcesWithPlayerId: Resources? = null

        override fun onCreate(savedInstanceState: Bundle?) {
            // The device window has no action bar above the player.
            requestWindowFeature(Window.FEATURE_NO_TITLE)
            super.onCreate(savedInstanceState)
        }

        @Suppress("DEPRECATION")
        override fun getResources(): Resources {
            resourcesWithPlayerId?.let { return it }

            val base = super.getResources()
            val wrapped = object : Resources(base.assets, base.displayMetrics, base.configuration) {
                override fun getIdentifier(name: String, defType: String?, defPackage: String?): Int =
                    if (name == "inset_controls_overlay_wrapper") {
                        PLAYER_ID
                    } else {
                        super.getIdentifier(name, defType, defPackage)
                    }
            }
            resourcesWithPlayerId = wrapped
            return wrapped
        }
    }

    @Before
    fun setUp() {
        clearReseamContext()
        val application = RuntimeEnvironment.getApplication()
        SettingsMigrationTest.installSettingsAssets(application)
        Reseam.init(application)

        SwipeControlsSettings.swipePortrait.value = true
        PlayerType.setFromString("WATCH_WHILE_MAXIMIZED")

        val controller = Robolectric.buildActivity(ZoneHost::class.java).create()
        host = controller.get()
        controls = FrameLayout(host)
        controls.addView(
            View(host).apply { id = PLAYER_ID },
            FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, PLAYER_HEIGHT).apply {
                topMargin = PLAYER_TOP
            },
        )
        host.setContentView(controls)
        controller.start().resume().visible()
        shadowOf(Looper.getMainLooper()).idle()

        config = SwipeControlsConfigurationProvider()
        zones = SwipeZonesController(config, host) { Rectangle(0, 0, controls.width, controls.height) }
    }

    @After
    fun resetSettings() {
        PlayerType.setFromString("NONE")
        SwipeControlsSettings.swipePortrait.reset()
        SwipeControlsSettings.swipeLeftZone.reset()
        SwipeControlsSettings.swipeRightZone.reset()
        SwipeControlsSettings.swipeTopZone.reset()
        SwipeControlsSettings.swipeBottomZone.reset()
    }

    @Test
    fun theTestScreenHasTheDensityOfTheDevice() {
        assertEquals(52, Utils.dipToPixels(20f))
        assertEquals(105, Utils.dipToPixels(40f))
        assertTrue("The player must span the screen width, got ${controls.width}", controls.width in 1078..1080)

        val location = IntArray(2)
        controls.getChildAt(0).getLocationInWindow(location)
        assertEquals("The player must start at the status bar edge", PLAYER_TOP, location[1])
    }

    @Test
    fun aTouchBelowThePlayerLeavesTheGestureToTheWatchPage() {
        // The first swipe of the round started at y 1500, in the feed below the player.
        assertNull(zones.preparePortraitTouch(controls, down(250, 1500)))
    }

    @Test
    fun aVerticalSwipeBetweenTheLeftZoneAndTheCenterDoesNothing() {
        // The second swipe of the round started at x 250, 3 px right of the left zone and inside the bottom strip.
        val origin = Point(250, 650)

        assertNotNull(zones.preparePortraitTouch(controls, down(origin.x, origin.y)))
        assertTrue("The left zone must end before x 250, ends at ${zones.left.right}", zones.left.right in 246..247)
        assertEquals(SwipeZoneAction.OFF, zones.actionAt(origin, SwipeDirection.VERTICAL))
        assertEquals(SwipeZoneAction.SPEED, zones.actionAt(origin, SwipeDirection.HORIZONTAL))
    }

    @Test
    fun aVerticalSwipeInTheSideZonesAdjustsBrightnessAndVolume() {
        val left = Point(150, 520)
        val right = Point(930, 520)

        assertNotNull(zones.preparePortraitTouch(controls, down(left.x, left.y)))
        assertEquals(SwipeZoneAction.BRIGHTNESS, zones.actionAt(left, SwipeDirection.VERTICAL))
        assertNotNull(zones.preparePortraitTouch(controls, down(right.x, right.y)))
        assertEquals(SwipeZoneAction.VOLUME, zones.actionAt(right, SwipeDirection.VERTICAL))
    }

    @Test
    fun aHorizontalSwipeNeedsTheTopOrBottomStrip() {
        val top = Point(540, 200)
        val bottom = Point(540, 640)
        val middle = Point(540, 420)

        assertNotNull(zones.preparePortraitTouch(controls, down(top.x, top.y)))
        assertEquals(SwipeZoneAction.SEEK, zones.actionAt(top, SwipeDirection.HORIZONTAL))
        assertEquals(SwipeZoneAction.OFF, zones.actionAt(top, SwipeDirection.VERTICAL))
        assertNotNull(zones.preparePortraitTouch(controls, down(bottom.x, bottom.y)))
        assertEquals(SwipeZoneAction.SPEED, zones.actionAt(bottom, SwipeDirection.HORIZONTAL))
        assertNull(zones.preparePortraitTouch(controls, down(middle.x, middle.y)))
    }

    @Test
    fun anUnassignedSideLeavesItsTouchesToThePlayer() {
        SettingValues.save(SwipeControlsSettings.swipeLeftZone, SwipeZoneAction.OFF)

        assertNull(zones.preparePortraitTouch(controls, down(150, 520)))
        assertNotNull(zones.preparePortraitTouch(controls, down(930, 520)))
    }

    @Test
    fun portraitNeedsItsSettingButFullscreenDoesNot() {
        assertTrue(config.enableSwipeControls)

        SwipeControlsSettings.swipePortrait.value = false
        assertFalse(config.enableSwipeControls)

        PlayerType.setFromString("WATCH_WHILE_FULLSCREEN")
        assertTrue(config.enableSwipeControls)
    }

    @Test
    fun noAssignedZoneDisablesSwipesInBothModes() {
        for (zone in allZones()) {
            SettingValues.save(zone, SwipeZoneAction.OFF)
        }

        assertFalse(config.enableSwipeControls)
        PlayerType.setFromString("WATCH_WHILE_FULLSCREEN")
        assertFalse(config.enableSwipeControls)
    }

    @Test
    fun thePortraitRowNeedsAnAssignedZone() {
        assertTrue(RowAvailability.isEnabled("revanced_swipe_portrait"))

        for (zone in allZones()) {
            SettingValues.save(zone, SwipeZoneAction.OFF)
        }
        assertFalse(RowAvailability.isEnabled("revanced_swipe_portrait"))

        SettingValues.save(SwipeControlsSettings.swipeBottomZone, SwipeZoneAction.SEEK)
        assertTrue(RowAvailability.isEnabled("revanced_swipe_portrait"))
    }

    private fun allZones() = listOf(
        SwipeControlsSettings.swipeLeftZone,
        SwipeControlsSettings.swipeRightZone,
        SwipeControlsSettings.swipeTopZone,
        SwipeControlsSettings.swipeBottomZone,
    )

    private fun down(x: Int, y: Int): MotionEvent =
        MotionEvent.obtain(0L, 0L, MotionEvent.ACTION_DOWN, x.toFloat(), y.toFloat(), 0)

    private fun clearReseamContext() {
        // Reseam retains its first application and cached bundle across this Robolectric sandbox.
        val bundles = ReflectionHelpers.getStaticField<MutableMap<*, *>>(Reseam::class.java, "bundles")
        bundles.clear()
        ReflectionHelpers.setStaticField(Reseam::class.java, "app", null)
    }

    private companion object {
        const val PLAYER_ID = 0x7f0b0100
        const val PLAYER_TOP = 128
        const val PLAYER_HEIGHT = 608
    }
}
