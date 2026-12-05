package app.morphe.extension.youtube.patches.shorts

import app.morphe.extension.youtube.settings.ShortsPlayerComponentsAnimationFeedbackSettings
import app.morphe.extension.shared.settings.SettingValues
import app.morphe.extension.shared.utils.ResourceUtils
import app.morphe.extension.youtube.patches.utils.LottieAnimationViewPatch
import app.reseam.runtime.Export
import com.airbnb.lottie.LottieAnimationView

@Suppress("unused")
object AnimationFeedbackPatch {
    private val CURRENT_TYPE = SettingValues.enumValue(ShortsPlayerComponentsAnimationFeedbackSettings.animationType, AnimationFeedbackPatch.AnimationType::class.java)

    private const val PAUSE_FEEDBACK = "pause_tap_feedback"
    private const val PLAY_FEEDBACK = "play_tap_feedback"

    /**
     * Injection point.
     */
    @Export
    @JvmStatic
    fun getShortsLikeFeedbackId(originalId: Int): Int {
        return if (CURRENT_TYPE == AnimationType.ORIGINAL || CURRENT_TYPE.rawRes == 0)
            return originalId
        else CURRENT_TYPE.rawRes
    }

    /**
     * Injection point.
     */
    @Export
    @JvmStatic
    fun setShortsLikeFeedback(lottieAnimationView: LottieAnimationView?) {
        if (CURRENT_TYPE != AnimationType.ORIGINAL) {
            lottieAnimationView?.let {
                LottieAnimationViewPatch.setLottieAnimationRawResources(
                    it,
                    CURRENT_TYPE.rawRes
                )
            }
        }
    }

    /**
     * Injection point.
     */
    @Export
    @JvmStatic
    fun setShortsPauseFeedback(lottieAnimationView: LottieAnimationView?) {
        setPlayPauseFeedback(lottieAnimationView, PAUSE_FEEDBACK)
    }

    /**
     * Injection point.
     */
    @Export
    @JvmStatic
    fun setShortsPlayFeedback(lottieAnimationView: LottieAnimationView?) {
        setPlayPauseFeedback(lottieAnimationView, PLAY_FEEDBACK)
    }

    private fun setPlayPauseFeedback(lottieAnimationView: LottieAnimationView?, feedback: String) {
        if (lottieAnimationView == null) {
            return
        }

        val rawName = PlayPauseFeedbackBackground.getRawName(
            feedback,
            ShortsPlayerComponentsAnimationFeedbackSettings.hideShortsPlayPauseButtonBackground.value,
            SettingValues.intValue(ShortsPlayerComponentsAnimationFeedbackSettings.shortsPlayPauseButtonBackgroundOpacity)
        ) ?: return

        val rawRes = ResourceUtils.getRawIdentifier(rawName)
        if (rawRes != 0) {
            LottieAnimationViewPatch.setLottieAnimationRawResources(lottieAnimationView, rawRes)
        }
    }

    enum class AnimationType(jsonName: String) {
        /**
         * Unmodified type, and same as un-patched.
         */
        ORIGINAL(""),
        THUMBS_UP("like_tap_feedback"),
        THUMBS_UP_CAIRO("like_tap_feedback_cairo"),
        HEART("like_tap_feedback_heart"),
        HEART_TINT("like_tap_feedback_heart_tint"),
        HIDDEN("like_tap_feedback_hidden");

        /**
         * Animation id.
         */
        val rawRes: Int = if (jsonName.isNotEmpty())
            ResourceUtils.getRawIdentifier(jsonName)
        else
            0
    }
}
