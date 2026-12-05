/*
 * Copyright (C) 2026 lavinhoque33
 *
 * This file is part of the revanced-patches project:
 * https://github.com/anddea/revanced-patches
 *
 * Licensed under the GNU General Public License v3.0.
 * Written by lavinhoque33, 2026-11-20.
 * Modified by lavinhoque33, 2026-12-04.
 *
 * ------------------------------------------------------------------------
 * GPLv3 Section 7 – Additional Terms & Attribution Requirements
 * ------------------------------------------------------------------------
 *
 * This file contains substantial original work by the author(s) listed above.
 *
 * In accordance with Section 7 of the GNU General Public License v3.0,
 * the following additional terms apply to this file:
 *
 * 1. Source Credit Preservation (Section 7(b)): This specific copyright notice
 *    and the list of original authors above must be preserved in any copy
 *    or derivative work. You may add your own copyright notice below it,
 *    but you may not remove the original one.
 *
 * 2. Origin & Modification Marking (Section 7(c)): Modified versions must be
 *    clearly marked as such (e.g., by adding a "Modified by" line or a new
 *    copyright notice) and must not be misrepresented as the original work.
 *
 * 3. Version Control Attribution (Section 7(b)): Any ports or substantial
 *    modifications must retain historical authorship credit in version control
 *    systems (e.g., Git), listing original author(s) appropriately and
 *    modifiers as committers or co-authors.
 *
 * 4. User Interface Attribution (Section 7(b)): Any works containing or
 *    derived from this material must maintain a visible credit or
 *    acknowledgment to the original author(s) within the application's
 *    user interface (e.g., in an "About" or "Credits" section).
 */
package app.morphe.extension.youtube.patches.overlaybutton

import android.content.res.Configuration
import android.view.View
import app.morphe.extension.shared.utils.Logger
import app.morphe.extension.shared.utils.ResourceUtils
import app.morphe.extension.youtube.patches.video.VideoQualityPatch
import app.morphe.extension.youtube.settings.FeedVideoActionsSettings
import app.morphe.extension.youtube.shared.PlayerControlButton
import app.morphe.extension.youtube.shared.PlayerType
import app.morphe.extension.youtube.shared.RootView.isAdProgressTextVisible
import app.morphe.extension.youtube.utils.VideoUtils
import app.reseam.runtime.Export
import java.lang.ref.WeakReference

@Suppress("unused") // Called by the player controls hooks.
object VideoQualityDialogButton {
    private const val BUTTON_ID = "revanced_video_quality_dialog_button"
    private var button: PlayerControlButton? = null
    private var controlsRoot: WeakReference<View>? = null

    /**
     * Injection point.
     */
    @JvmStatic
    @Export
    fun initializeButton(controlsView: View) {
        try {
            if (!hasQualityLayout(controlsView)) {
                button = null
                controlsRoot = null
                return
            }

            button = PlayerControlButton(
                controlsViewGroup = controlsView,
                imageViewButtonId = BUTTON_ID,
                buttonVisibility = ::isEnabled,
                onClickListener = { view: View ->
                    if (view.isShown && isEnabled()) {
                        VideoUtils.showOverlayVideoQualityDialog(view.context)
                    }
                },
            )
            controlsRoot = WeakReference(controlsView)
            onEffectiveQualityChanged()
        } catch (ex: Exception) {
            Logger.printException({ "initializeButton failure" }, ex)
        }
    }

    /**
     * Injection point.
     */
    @JvmStatic
    @Export
    fun setVisibility(visible: Boolean, animated: Boolean) {
        if (visible) onEffectiveQualityChanged()
        button?.setVisibility(visible, animated)
    }

    /**
     * Injection point.
     */
    @JvmStatic
    @Export
    fun setVisibilityImmediate(visible: Boolean) {
        if (visible) onEffectiveQualityChanged()
        button?.setVisibilityImmediate(visible)
    }

    /**
     * Injection point.
     */
    @JvmStatic
    @Export
    fun setVisibilityNegatedImmediate() {
        button?.setVisibilityNegatedImmediate()
    }

    /**
     * Injection point. Called when the playback quality that the player reports changes.
     */
    @JvmStatic
    @Export
    fun onEffectiveQualityChanged() {
        val label = button?.imageView() as? VideoQualityLabelButton ?: return
        if (!FeedVideoActionsSettings.overlayButtonVideoQuality.value) return

        val resolution = VideoQualityPatch.getEffectiveQuality()?.patch_getResolution() ?: 0
        label.updateQuality(resolution, FeedVideoActionsSettings.overlayButtonVideoQualityResolution.value)
    }

    /**
     * Injection point. The quality entry that the timestamp menu has is not needed while this button shows it.
     *
     * @return If [timestamp] belongs to the controls of this button, and the button is in the visible buttons.
     */
    @JvmStatic
    @Export
    fun replacesTimestampQuality(timestamp: View): Boolean {
        val root = controlsRoot?.get() ?: return false
        if (!isEnabled()) return false

        val maxButtons = if (root.resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE) {
            FeedVideoActionsSettings.overlayButtonsMaxLandscape.value
        } else {
            FeedVideoActionsSettings.overlayButtonsMaxPortrait.value
        }
        if (maxButtons <= 0) return false

        // The stock timestamp and the added button share the inflated bottom-controls layout.
        var child: View? = timestamp
        while (child != null && child !== root) {
            child = child.parent as? View
        }

        return child === root
    }

    /**
     * The button needs its label view and placeholder, which only the bottom controls layouts of the patch have.
     */
    private fun hasQualityLayout(controlsView: View): Boolean {
        val buttonId = ResourceUtils.getIdIdentifier(BUTTON_ID)
        val placeholderId = ResourceUtils.getIdIdentifier("${BUTTON_ID}_placeholder")

        return buttonId != 0 && placeholderId != 0 &&
            controlsView.findViewById<View>(buttonId) is VideoQualityLabelButton &&
            controlsView.findViewById<View>(placeholderId) != null
    }

    private fun isEnabled(): Boolean {
        return FeedVideoActionsSettings.overlayButtonVideoQuality.value
            && PlayerType.current.isMaximizedOrFullscreenOrSliding()
            && !isAdProgressTextVisible()
    }
}
