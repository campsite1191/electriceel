package com.google.android.exoplayer2.video

/**
 * What the video surface tells the display it plays at, with [android.view.Surface.setFrameRate]
 * (Android 12+): the display may then switch its refresh rate, as the user's "Match content frame
 * rate" setting allows, e.g. seamlessly with HDMI QMS. Kept in ExoPlayer 2's package: the app's
 * diagnostics and AFR controller speak this type (see AutoFrameRateController), and Media3 moved
 * the telling from its renderer to the surface itself.
 *
 * @property frameRate The frame rate to tell, in fps.
 * @property changeFrameRateStrategy [CHANGE_FRAME_RATE_ONLY_IF_SEAMLESS] or [CHANGE_FRAME_RATE_ALWAYS].
 */
class VideoFrameRateHint private constructor(
    @JvmField val frameRate: Float,
    @JvmField val changeFrameRateStrategy: Int,
) {

    override fun equals(other: Any?): Boolean =
        this === other || (other is VideoFrameRateHint
            && frameRate.compareTo(other.frameRate) == 0
            && changeFrameRateStrategy == other.changeFrameRateStrategy)

    override fun hashCode(): Int =
        31 * frameRate.toBits() + changeFrameRateStrategy

    override fun toString(): String =
        "VideoFrameRateHint{frameRate=$frameRate, strategy=" +
            (if (changeFrameRateStrategy == CHANGE_FRAME_RATE_ALWAYS) "always" else "only if seamless") +
            "}"

    companion object {
        /** Switch only if the switch is seamless. The value of [android.view.Surface.CHANGE_FRAME_RATE_ONLY_IF_SEAMLESS]. */
        const val CHANGE_FRAME_RATE_ONLY_IF_SEAMLESS = 0

        /** Switch even if the screen goes blank, if the user's setting is "Always". The value of [android.view.Surface.CHANGE_FRAME_RATE_ALWAYS]. */
        const val CHANGE_FRAME_RATE_ALWAYS = 1

        /**
         * A fixed rate, e.g. the refresh rate the app switched the display to itself, so the display
         * isn't taken elsewhere.
         */
        @JvmStatic
        fun ofRate(frameRate: Float, changeFrameRateStrategy: Int): VideoFrameRateHint {
            require(frameRate > 0 && !frameRate.isInfinite()) { "frameRate: $frameRate" }
            require(
                changeFrameRateStrategy == CHANGE_FRAME_RATE_ONLY_IF_SEAMLESS ||
                    changeFrameRateStrategy == CHANGE_FRAME_RATE_ALWAYS
            ) { "changeFrameRateStrategy: $changeFrameRateStrategy" }

            return VideoFrameRateHint(frameRate, changeFrameRateStrategy)
        }
    }
}
