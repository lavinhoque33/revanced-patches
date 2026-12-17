/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0.
 * Written by lavin33, 2026-12-04
 */

@file:Suppress("INVISIBLE_REFERENCE", "INVISIBLE_MEMBER")

package app.morphe.extension.shared.settings

import android.content.Context
import android.graphics.Rect
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.widget.FrameLayout
import app.reseam.runtime.ui.ItemGroup
import app.reseam.runtime.ui.ListItem

/**
 * Holds one group of search results and long-presses its greyed rows. Android never starts a long press on a
 * disabled view, but a greyed match is still a result that has to open its page, so the group watches the touches
 * itself. Enabled rows keep their own long-press listener.
 */
internal class DisabledRowLongPress(
    context: Context,
    val group: ItemGroup,
    private val onPress: (ListItem) -> Unit,
) : FrameLayout(context) {
    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop
    private var pressed: ListItem? = null
    private var downX = 0f
    private var downY = 0f
    private val fire = Runnable {
        val row = pressed ?: return@Runnable
        pressed = null
        performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
        onPress(row)
    }

    init {
        addView(group, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
    }

    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> begin(event)
            MotionEvent.ACTION_MOVE -> if (movedTooFar(event)) cancel()
            else -> cancel()
        }
        return super.dispatchTouchEvent(event)
    }

    override fun onDetachedFromWindow() {
        cancel()
        super.onDetachedFromWindow()
    }

    private fun begin(event: MotionEvent) {
        cancel()
        pressed = greyedRowAt(event.x.toInt(), event.y.toInt()) ?: return
        downX = event.x
        downY = event.y
        postDelayed(fire, ViewConfiguration.getLongPressTimeout().toLong())
    }

    private fun cancel() {
        removeCallbacks(fire)
        pressed = null
    }

    private fun movedTooFar(event: MotionEvent) =
        Math.abs(event.x - downX) > touchSlop || Math.abs(event.y - downY) > touchSlop

    private fun greyedRowAt(x: Int, y: Int): ListItem? {
        val bounds = Rect()
        for (index in 0 until group.childCount) {
            val row = group.getChildAt(index) as? ListItem ?: continue
            if (row.isEnabled || row.visibility != View.VISIBLE) continue

            row.getHitRect(bounds)
            if (bounds.contains(x - group.left, y - group.top)) return row
        }
        return null
    }
}
