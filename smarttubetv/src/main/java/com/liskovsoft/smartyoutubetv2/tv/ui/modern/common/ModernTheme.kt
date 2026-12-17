package com.liskovsoft.smartyoutubetv2.tv.ui.modern.common

import android.view.animation.Interpolator
import android.view.animation.LinearInterpolator
import androidx.core.view.animation.PathInterpolatorCompat

/**
 * Motion tokens of the modern interface. See docs/modern-ui/tokens.md
 */
object ModernTheme {
    /** Rail open/close, opacity changes, focus indicator. */
    const val ANIM_FAST_MS = 150

    /** Row and column scrolling. */
    const val ANIM_SCROLL_MS = 300

    /** Entries fading in/out. */
    const val ANIM_FADE_MS = 300

    /** Thumbnail fade-out when the inline preview starts. */
    const val ANIM_PREVIEW_FADE_MS = 1500

    @JvmStatic
    fun fastInterpolator(): Interpolator = LinearInterpolator()

    @JvmStatic
    fun scrollInterpolator(): Interpolator = PathInterpolatorCompat.create(0.26f, 0.86f, 0.44f, 0.985f)

    @JvmStatic
    fun fadeInterpolator(): Interpolator = PathInterpolatorCompat.create(0.2f, 0f, 0f, 1f)

    @JvmStatic
    fun previewFadeInterpolator(): Interpolator = PathInterpolatorCompat.create(0.05f, 0f, 0f, 1f)
}
