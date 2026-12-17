package com.liskovsoft.smartyoutubetv2.tv.ui.modern.search

import android.animation.ValueAnimator
import android.view.animation.LinearInterpolator
import android.widget.ImageView
import androidx.core.widget.ImageViewCompat
import com.liskovsoft.smartyoutubetv2.tv.ui.modern.common.ModernColorScheme
import kotlin.math.PI
import kotlin.math.cos

/**
 * The mic of the voice search: in the accent while it listens, focused or not, and throbbing.
 */
class ModernVoiceMic(private val mic: ImageView) {
    private var throb: ValueAnimator? = null

    init {
        mic.background = ModernColorScheme.micBackground(mic.context)
        ImageViewCompat.setImageTintList(mic, ModernColorScheme.micTint(mic.context))
    }

    fun setListening(listening: Boolean) {
        mic.isActivated = listening

        if (listening) {
            startThrob()
        } else {
            stopThrob()
        }
    }

    private fun startThrob() {
        if (throb != null) {
            return
        }

        throb = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = THROB_MS
            interpolator = LinearInterpolator()
            repeatCount = ValueAnimator.INFINITE
            addUpdateListener { animation -> setScale(scaleAt(animation.animatedValue as Float)) }
            start()
        }
    }

    private fun stopThrob() {
        throb?.cancel()
        throb = null
        setScale(1f)
    }

    private fun setScale(scale: Float) {
        mic.scaleX = scale
        mic.scaleY = scale
    }

    companion object {
        const val SCALE_MAX = 1.15f
        const val THROB_MS = 1200L

        /**
         * Out and back once a throb, easing at both ends.
         */
        @JvmStatic
        fun scaleAt(phase: Float): Float {
            return 1f + (SCALE_MAX - 1f) * (1f - cos(2 * PI * phase).toFloat()) / 2f
        }
    }
}
