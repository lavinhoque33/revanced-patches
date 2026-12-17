/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0.
 * Modified by lavin33, 2026-12-04
 */

package app.morphe.extension.shared.settings

import android.animation.ValueAnimator
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.content.res.ColorStateList
import android.os.Looper
import android.view.View
import android.widget.LinearLayout
import android.widget.ScrollView
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.util.ReflectionHelpers
import java.time.Duration

@RunWith(RobolectricTestRunner::class)
@Config(manifest = Config.NONE, sdk = [28])
class SettingsSearchNavigationTest {
    private class FakeStack(var pages: List<String>) : SettingsSearchNavigation.PageStack {
        val shown = ArrayList<Pair<Int, List<String>>>()

        override fun ids() = pages

        override fun show(kept: Int, added: List<String>) {
            shown += kept to added
            pages = pages.take(kept) + added
        }
    }

    private val original = SettingsSearchNavigation.pageStack

    @After
    fun restore() {
        SettingsSearchNavigation.pageStack = original
        ReflectionHelpers.setStaticField(ValueAnimator::class.java, "sDurationScale", 1f)
    }

    @Test
    fun deepNavigationKeepsOnlySharedAncestors() {
        assertEquals(0, SettingsSearchNavigation.commonPageDepth(emptyList(), listOf("", "player")))
        assertEquals(1, SettingsSearchNavigation.commonPageDepth(listOf("", "feed"), listOf("", "player")))
        assertEquals(2, SettingsSearchNavigation.commonPageDepth(listOf("", "player", "a"), listOf("", "player", "b")))
        assertEquals(2, SettingsSearchNavigation.commonPageDepth(listOf("", "player", "a"), listOf("", "player")))
        assertEquals(3, SettingsSearchNavigation.commonPageDepth(listOf("", "a", "b"), listOf("", "a", "b", "c")))
    }

    @Test
    fun openingAResultReplacesOnlyThePagesBelowTheSharedAncestor() {
        val stack = FakeStack(listOf("", "feed", "filters"))
        SettingsSearchNavigation.pageStack = { if (it == "rvx-lavin") stack else null }

        assertTrue(SettingsSearchNavigation.open("rvx-lavin", listOf("", "player", "captions"), null))
        assertEquals(1 to listOf("player", "captions"), stack.shown.last())
        assertTrue(SettingsSearchNavigation.open("rvx-lavin", listOf("", "player"), null))
        assertEquals(2 to emptyList<String>(), stack.shown.last())
        assertFalse(SettingsSearchNavigation.open("other", listOf("", "player"), null))
    }

    @Test
    fun aGreyedOrMissingRowIsRevealedThroughTheRowThatTurnsItOn() {
        val context = RuntimeEnvironment.getApplication()
        val enabled = View(context)
        val greyed = View(context).apply { isEnabled = false }
        val controller = View(context)

        assertSame(enabled, SettingsSearchNavigation.rowToReveal(enabled, controller))
        assertSame(controller, SettingsSearchNavigation.rowToReveal(greyed, controller))
        assertSame(controller, SettingsSearchNavigation.rowToReveal(null, controller))
        assertSame(greyed, SettingsSearchNavigation.rowToReveal(greyed, null))
        assertNull(SettingsSearchNavigation.rowToReveal(null, null))
    }

    @Test
    fun revealOfARowThatIsMissingOrNeverAttachedEndsQuietly() {
        val context = RuntimeEnvironment.getApplication()
        val scroll = ScrollView(context).apply { addView(LinearLayout(context)) }
        val target = SettingsSearchNavigation.Destination("rvx-lavin", "player", "missing", 0, null, 0, 0)

        SettingsSearchNavigation.reveal(scroll, target)
        repeat(70) { scroll.viewTreeObserver.dispatchOnPreDraw() }
        shadowOf(Looper.getMainLooper()).idle()
        assertEquals(0, scroll.scrollY)
    }

    @Test
    fun highlightWithoutAnimationsKeepsTheTintForTheSameTime() {
        ReflectionHelpers.setStaticField(ValueAnimator::class.java, "sDurationScale", 0f)
        val context = RuntimeEnvironment.getApplication()
        val fill = GradientDrawable().apply { setColor(Color.WHITE) }
        val row = View(context).apply { background = RippleDrawable(ColorStateList.valueOf(Color.GRAY), fill, null) }

        SettingsSearchNavigation.highlight(row, Color.WHITE, Color.BLUE)
        val tinted = fill.color!!.defaultColor
        assertTrue(tinted != Color.WHITE)

        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(1000))
        assertEquals(tinted, fill.color!!.defaultColor)
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(600))
        assertEquals(Color.WHITE, fill.color!!.defaultColor)
    }
}
