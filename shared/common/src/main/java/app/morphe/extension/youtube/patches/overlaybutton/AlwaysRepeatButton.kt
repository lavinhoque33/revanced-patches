// Modified by lavinhoque33, 2026-12-04.
// Modified by lavin33, 2026-12-04.

package app.morphe.extension.youtube.patches.overlaybutton

import app.morphe.extension.youtube.settings.PlayerButtonsSettings
import app.morphe.extension.youtube.settings.FeedVideoActionsSettings
import android.graphics.ColorFilter
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.util.TypedValue
import android.view.View
import android.widget.ImageView
import androidx.core.graphics.toColorInt
import app.morphe.extension.shared.utils.Logger
import app.morphe.extension.shared.utils.ResourceUtils
import app.morphe.extension.shared.utils.Utils.showToastShort
import app.morphe.extension.youtube.settings.PlayerIconSettings
import app.morphe.extension.youtube.settings.YouTubeSettingsStrings
import app.morphe.extension.youtube.shared.PlayerControlButton
import app.morphe.extension.youtube.shared.RootView.isAdProgressTextVisible
import app.morphe.extension.youtube.videoplayer.PlayerIcons
import app.reseam.runtime.Export

@Suppress("unused")
object AlwaysRepeatButton {
    private val alwaysRepeat = PlayerButtonsSettings.alwaysRepeat
    private val alwaysRepeatPause = PlayerButtonsSettings.alwaysRepeatPause
    private val cf: ColorFilter =
        PorterDuffColorFilter("#fffffc79".toColorInt(), PorterDuff.Mode.SRC_ATOP)
    private var instance: PlayerControlButton? = null

    /**
     * Injection point.
     */
    @JvmStatic
    @Export
    fun initializeButton(controlsView: View) {
        try {
            instance = PlayerControlButton(
                controlsViewGroup = controlsView,
                imageViewButtonId = "revanced_always_repeat_button",
                buttonVisibility = { isButtonEnabled() },
                onClickListener = { view: View ->
                    toggleRepeat()
                    updateRepeatState(view as ImageView)
                },
                onLongClickListener = { view: View ->
                    toggleRepeatPause()
                    updateRepeatState(view as ImageView)
                    true
                }
            )
            instance?.setStyledIcon(
                iconName = "morphe_loop_video_button_off",
                activatedIconName = "morphe_loop_video_button_on",
                activatedState = android.R.attr.state_selected,
                activatedTintColor = activatedTint(controlsView),
            )
            instance?.imageView()?.let(::updateRepeatState)
        } catch (ex: Exception) {
            Logger.printException({ "initializeButton failure" }, ex)
        }
    }

    /**
     * injection point
     */
    @JvmStatic
    @Export
    fun setVisibilityNegatedImmediate() {
        instance?.setVisibilityNegatedImmediate()
    }

    /**
     * injection point
     */
    @JvmStatic
    @Export
    fun setVisibilityImmediate(visible: Boolean) {
        instance?.setVisibilityImmediate(visible)
    }

    /**
     * injection point
     */
    @JvmStatic
    @Export
    fun setVisibility(visible: Boolean, animated: Boolean) {
        instance?.setVisibility(visible, animated)
    }

    private fun isButtonEnabled(): Boolean {
        return FeedVideoActionsSettings.overlayButtonAlwaysRepeat.value
                && !isAdProgressTextVisible()
    }

    @JvmStatic
    fun activatedTint(view: View): Int? {
        if (PlayerIconSettings.playerIconStyle.value == PlayerIcons.Style.CUSTOM.name) return null

        val attr = ResourceUtils.getAttrIdentifier("ytCallToAction")
        if (attr == 0) return null

        val value = TypedValue()
        if (!view.context.theme.resolveAttribute(attr, value, true)) return null
        return value.data.takeIf { value.type in TypedValue.TYPE_FIRST_COLOR_INT..TypedValue.TYPE_LAST_COLOR_INT }
    }

    @JvmStatic
    fun toggleRepeat() {
        if (alwaysRepeatPause.value) {
            showToastShort(YouTubeSettingsStrings.revancedOverlayButtonNotAllowedWarning)
            return
        }
        alwaysRepeat.value = !alwaysRepeat.value
    }

    /**
     * Switches always repeat from outside of the button, such as from the launcher of the hold gesture,
     * and shows the new state on the button. A repeat that pauses after repeating is switched off,
     * since the button asks for a tap and hold to change that.
     */
    @JvmStatic
    fun toggleRepeatFromLauncher() {
        if (alwaysRepeatPause.value) {
            alwaysRepeatPause.value = false
            alwaysRepeat.value = false
        } else {
            alwaysRepeat.value = !alwaysRepeat.value
        }
        showToastShort(
            if (alwaysRepeat.value) YouTubeSettingsStrings.morpheHoldGestureLauncherLoopToastOn
            else YouTubeSettingsStrings.morpheHoldGestureLauncherLoopToastOff
        )
        instance?.imageView()?.let(::updateRepeatState)
    }

    @JvmStatic
    fun toggleRepeatPause() {
        alwaysRepeat.value = true
        alwaysRepeatPause.value = !alwaysRepeatPause.value
    }

    @JvmStatic
    fun updateRepeatState(imageView: ImageView) {
        imageView.isSelected = alwaysRepeat.value
        imageView.colorFilter = if (alwaysRepeatPause.value) cf else null
    }

}