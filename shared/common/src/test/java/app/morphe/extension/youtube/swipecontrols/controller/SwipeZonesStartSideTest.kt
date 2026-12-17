/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0.
 * Modified by lavin33, 2026-12-04.
 * Written by lavinhoque33, 2026-12-04.
 */

package app.morphe.extension.youtube.swipecontrols.controller

import android.app.Activity
import app.morphe.extension.shared.settings.SettingValues
import app.morphe.extension.shared.settings.SettingsMigrationTest
import app.morphe.extension.youtube.settings.SwipeControlsSettings
import app.morphe.extension.youtube.shared.PlayerType
import app.morphe.extension.youtube.swipecontrols.SwipeControlsConfigurationProvider
import app.morphe.extension.youtube.swipecontrols.misc.Point
import app.morphe.extension.youtube.swipecontrols.misc.Rectangle
import app.morphe.extension.youtube.swipecontrols.misc.SwipeSide
import app.reseam.runtime.Reseam
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.android.controller.ActivityController
import org.robolectric.annotation.Config
import org.robolectric.util.ReflectionHelpers

/** The side where a swipe started decides where the vertical bar goes. It comes from the gesture bounds. */
@RunWith(RobolectricTestRunner::class)
@Config(manifest = Config.NONE, sdk = [34])
class SwipeZonesStartSideTest {
    private lateinit var activityController: ActivityController<Activity>

    @Before
    fun setUp() {
        clearReseamContext()
        val application = RuntimeEnvironment.getApplication()
        SettingsMigrationTest.installSettingsAssets(application)
        Reseam.init(application)

        PlayerType.setFromString("NONE")
        activityController = Robolectric.buildActivity(Activity::class.java).setup()
    }

    @After
    fun tearDown() {
        SwipeControlsSettings.swipeVerticalZone.reset()
        SwipeControlsSettings.swipeHorizontalZone.reset()
        activityController.close()
    }

    private fun zonesIn(player: Rectangle) =
        SwipeZonesController(SwipeControlsConfigurationProvider(), activityController.get()) { player }

    private fun sideAt(zones: SwipeZonesController, x: Int) = zones.startSideAt(Point(x, MIDDLE_Y))

    @Test
    fun everyTouchInTheLeftZoneStartsOnTheLeftAndInTheRightZoneOnTheRight() {
        val zones = zonesIn(Rectangle(0, 0, 1000, 500))
        val left = zones.left
        val right = zones.right

        for (x in left.left..left.right) {
            assertEquals("x=$x", SwipeSide.LEFT, sideAt(zones, x))
        }
        for (x in right.left..right.right) {
            assertEquals("x=$x", SwipeSide.RIGHT, sideAt(zones, x))
        }
    }

    @Test
    fun theMiddleOfTheGestureBoundsBelongsToTheLeftSideAndOnePixelPastItToTheRight() {
        val zones = zonesIn(Rectangle(0, 0, 1000, 500))
        val boundsLeft = zones.left.left
        val boundsWidth = zones.right.right - boundsLeft
        val middle = boundsLeft + boundsWidth / 2

        assertEquals(SwipeSide.LEFT, sideAt(zones, middle))
        assertEquals(SwipeSide.RIGHT, sideAt(zones, middle + 1))
    }

    @Test
    fun theSideFollowsThePlayerBoundsNotTheScreen() {
        // A player on the right half of a wide screen: its own left edge, not the screen's, is its left side.
        val zones = zonesIn(Rectangle(600, 0, 400, 500))
        val left = zones.left
        val right = zones.right

        assertEquals(SwipeSide.LEFT, sideAt(zones, left.left))
        assertEquals(SwipeSide.LEFT, sideAt(zones, left.right))
        assertEquals(SwipeSide.RIGHT, sideAt(zones, right.left))
        assertEquals(SwipeSide.RIGHT, sideAt(zones, right.right))

        val boundsLeft = left.left
        val boundsWidth = right.right - boundsLeft
        assertEquals(SwipeSide.LEFT, sideAt(zones, boundsLeft + boundsWidth / 2))
        assertEquals(SwipeSide.RIGHT, sideAt(zones, boundsLeft + boundsWidth / 2 + 1))
    }

    @Test
    fun zonesMeetingAtTheMiddleStillSplitThereLikeTheLeftFirstZoneLookup() {
        // At the largest zone size the two zones share the middle pixel, and the left zone owns it.
        SettingValues.save(SwipeControlsSettings.swipeVerticalZone, 50.0)
        val zones = zonesIn(Rectangle(0, 0, 1000, 500))
        val left = zones.left
        val right = zones.right

        assertEquals(left.right, right.left)
        assertEquals(SwipeSide.LEFT, sideAt(zones, left.right))
        assertEquals(SwipeSide.RIGHT, sideAt(zones, right.left + 1))
    }

    @Test
    @Config(qualifiers = "mdpi")
    fun theWatchPlayersHorizontalZonesKeepTheirInsetsAndSideDeadZones() {
        SettingValues.save(SwipeControlsSettings.swipeHorizontalZone, 20.0)

        val zones = zonesIn(Rectangle(0, 0, 1000, 500))

        assertEquals(Rectangle(60, 40, 900, 80), zones.top)
        assertEquals(Rectangle(60, 360, 900, 80), zones.bottom)
    }

    private fun clearReseamContext() {
        // Reseam retains its first application and cached bundle across this Robolectric sandbox.
        val bundles = ReflectionHelpers.getStaticField<MutableMap<*, *>>(Reseam::class.java, "bundles")
        bundles.clear()
        ReflectionHelpers.setStaticField(Reseam::class.java, "app", null)
    }

    private companion object {
        const val MIDDLE_Y = 250
    }
}
