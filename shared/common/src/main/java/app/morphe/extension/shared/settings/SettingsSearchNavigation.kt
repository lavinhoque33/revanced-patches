/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0.
 * Modified by lavin33, 2026-12-04
 */

@file:Suppress("INVISIBLE_REFERENCE", "INVISIBLE_MEMBER", "EXPOSED_PARAMETER_TYPE")

package app.morphe.extension.shared.settings

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ArgbEvaluator
import android.animation.ValueAnimator
import android.graphics.Rect
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.view.ViewTreeObserver
import android.widget.ScrollView
import app.reseam.runtime.Export
import app.reseam.runtime.OpenPage
import app.reseam.runtime.ReseamBundle
import app.reseam.runtime.SettingsSession
import app.reseam.runtime.ui.ListItem
import java.lang.ref.WeakReference

/**
 * Opens a search result on its page and reveals the exact row. Pages always open without the engine's own reveal,
 * which throws for a key that is not a row of that page; this one gives up quietly instead.
 */
object SettingsSearchNavigation {
    /** The open settings pages, root first. */
    interface PageStack {
        fun ids(): List<String>

        /** Keeps the first [kept] pages, then opens [added] on top of them. */
        fun show(kept: Int, added: List<String>)
    }

    /** A row to reveal: [ordinal] picks among rows of the same key on the page; [controller] stands in when hidden. */
    internal class Destination(
        val bundle: String,
        val page: String,
        val key: String,
        val ordinal: Int,
        val controller: String?,
        val rest: Int,
        val accent: Int,
    )

    private const val HOLD_MS = 600L
    private const val FADE_MS = 900L
    private const val TINT = 0.24f
    private const val REVEAL_MARGIN_DP = 16f
    private const val MAX_WAIT_FRAMES = 60

    private var session = WeakReference<SettingsSession>(null)
    private var destination: Destination? = null

    /** The stack of the shown settings session; tests replace it. */
    internal var pageStack: (String) -> PageStack? = ::sessionStack

    @JvmStatic
    @Export
    fun track(current: SettingsSession) {
        session = WeakReference(current)
    }

    /** Number of open pages that stay open when [target] opens: their shared root-first prefix. */
    @JvmStatic
    fun commonPageDepth(current: List<String>, target: List<String>): Int {
        val limit = minOf(current.size, target.size)
        var depth = 0
        while (depth < limit && current[depth] == target[depth]) depth++
        return depth
    }

    /**
     * Opens [target] (the root, the ancestors and the page) keeping the shared ancestors, so Back walks up the real
     * parents of the page. Pages that stay open keep their query. Returns false without a settings session.
     */
    internal fun open(bundle: String, target: List<String>, reveal: Destination?): Boolean {
        val stack = pageStack(bundle) ?: return false
        val kept = commonPageDepth(stack.ids(), target)
        destination = reveal
        try {
            stack.show(kept, target.drop(kept))
        } finally {
            destination = null
        }
        return true
    }

    /** A greyed or missing row is revealed through the row that turns it on, when that row is on the page. */
    internal fun rowToReveal(own: View?, controller: View?): View? =
        if (own != null && own.isEnabled) own else controller ?: own

    /** Runs after the settings panel built [page]; reveals the pending destination if it is on that page. */
    @JvmStatic
    @Export
    fun reveal(scroll: ScrollView, bundle: ReseamBundle, page: String) {
        val target = destination?.takeIf { it.bundle == bundle.name && it.page == page } ?: return
        destination = null
        reveal(scroll, target)
    }

    internal fun reveal(scroll: ScrollView, target: Destination) {
        RowReveal(scroll, target).start()
    }

    /** The look of Reseam's own reveal: the row's fill tinted toward the accent, held, then faded back. */
    internal fun highlight(row: View, rest: Int, accent: Int) {
        val tinted = ArgbEvaluator().evaluate(TINT, rest, accent) as Int
        val fill = (row.background as? RippleDrawable)
            ?.takeIf { it.numberOfLayers > 0 }?.getDrawable(0) as? GradientDrawable
        if (fill != null) {
            fill.setColor(tinted)
            fade(tinted, rest, fill::setColor) {}
            return
        }

        // A row outside a group has no fill of its own; tint it from its overlay instead.
        val overlay = GradientDrawable().apply {
            setColor(tinted)
            cornerRadius = 12 * row.resources.displayMetrics.density
            setBounds(0, 0, row.width, row.height)
        }
        row.overlay.add(overlay)
        fade(tinted, tinted and 0x00ffffff, overlay::setColor) { row.overlay.remove(overlay) }
    }

    private fun fade(from: Int, to: Int, apply: (Int) -> Unit, done: () -> Unit) {
        if (!animatorsEnabled()) {
            // Reduced motion: keep the tint for the same time by the clock, then drop it without a fade.
            Handler(Looper.getMainLooper()).postDelayed({
                apply(to)
                done()
            }, HOLD_MS + FADE_MS)
            return
        }

        ValueAnimator.ofArgb(from, to).apply {
            startDelay = HOLD_MS
            duration = FADE_MS
            addUpdateListener { apply(it.animatedValue as Int) }
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) = done()
            })
            start()
        }
    }

    private fun animatorsEnabled() =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.O || ValueAnimator.areAnimatorsEnabled()

    private fun sessionStack(bundle: String): PageStack? {
        val current = session.get()?.takeIf { it.bundle.name == bundle } ?: return null
        return object : PageStack {
            override fun ids(): List<String> = current.pages.map { page: OpenPage -> page.id }

            override fun show(kept: Int, added: List<String>) {
                val pages = current.pages
                while (pages.size > kept) pages.removeAt(pages.lastIndex)
                added.forEach { pages.add(OpenPage(it, 0, "", null)) }
                val direction = if (added.isEmpty()) SettingsSession.Direction.BACKWARD
                else SettingsSession.Direction.FORWARD
                current.display(direction)
            }
        }
    }

    /** Waits until the target row is attached and laid out, then scrolls to it and highlights it once. */
    private class RowReveal(private val scroll: ScrollView, private val target: Destination) :
        ViewTreeObserver.OnPreDrawListener, View.OnAttachStateChangeListener {
        private var frames = 0
        private var observer: ViewTreeObserver? = null

        fun start() {
            observer = scroll.viewTreeObserver.also { it.addOnPreDrawListener(this) }
            scroll.addOnAttachStateChangeListener(this)
            scroll.invalidate()
        }

        override fun onPreDraw(): Boolean {
            val row = findRow()
            if (row != null && row.isAttachedToWindow && row.isLaidOut && row.height > 0 && scroll.height > 0) {
                stop()
                scrollTo(row)
                highlight(row, target.rest, target.accent)
            } else if (++frames >= MAX_WAIT_FRAMES || (row == null && scroll.isAttachedToWindow && frames > 1)) {
                stop()
            } else {
                scroll.postInvalidateOnAnimation()
            }
            return true
        }

        override fun onViewAttachedToWindow(view: View) = Unit

        override fun onViewDetachedFromWindow(view: View) = stop()

        private fun stop() {
            scroll.removeOnAttachStateChangeListener(this)
            observer?.takeIf(ViewTreeObserver::isAlive)?.removeOnPreDrawListener(this)
            scroll.viewTreeObserver.takeIf(ViewTreeObserver::isAlive)?.removeOnPreDrawListener(this)
            observer = null
        }

        /** The placement's own row, or the row that shows or enables it when the row is hidden or greyed. */
        private fun findRow(): View? {
            val placed = rowsWithKey(target.key)
            val row = placed.getOrNull(target.ordinal) ?: placed.lastOrNull()
            val controller = target.controller?.let { key -> rowsWithKey(key).firstOrNull(::isShown) }
            return rowToReveal(row?.takeIf(::isShown), controller)
        }

        private fun isShown(row: View) = row.visibility == View.VISIBLE

        private fun rowsWithKey(key: String): List<View> {
            val content = scroll.getChildAt(0) as? ViewGroup ?: return emptyList()
            return content.shownRows().filter { it.tag == key }.toList()
        }

        private fun ViewGroup.shownRows(): Sequence<View> = (0 until childCount).asSequence()
            .map(::getChildAt)
            .flatMap {
                when {
                    it is ListItem -> sequenceOf(it)
                    it is ViewGroup && it.visibility == View.VISIBLE -> it.shownRows()
                    else -> emptySequence()
                }
            }

        private fun scrollTo(row: View) {
            val content = scroll.getChildAt(0) as ViewGroup
            val rowBounds = bounds(content, row)
            val group = row.parent as? View
            val groupTop = group?.let { bounds(content, it).top } ?: rowBounds.top
            val margin = (REVEAL_MARGIN_DP * scroll.resources.displayMetrics.density).toInt()
            val nearLabel = rowBounds.top - groupTop <= scroll.height / 3
            scroll.scrollTo(0, ((if (nearLabel) groupTop else rowBounds.top) - margin).coerceAtLeast(0))
        }

        private fun bounds(content: ViewGroup, view: View) = Rect().also {
            view.getDrawingRect(it)
            content.offsetDescendantRectToMyCoords(view, it)
        }
    }
}
