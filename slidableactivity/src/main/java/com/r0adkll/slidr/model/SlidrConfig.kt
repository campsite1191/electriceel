package com.r0adkll.slidr.model

import android.graphics.Color
import androidx.annotation.ColorInt
import androidx.annotation.FloatRange
import androidx.customview.widget.ViewDragHelper

/**
 * This class contains the configuration information for all the options available in
 * this library
 */
class SlidrConfig private constructor() {

    private var mColorPrimary = -1
    private var mColorSecondary = -1
    private var mTouchSize = -1f
    private var mSensitivity = 1f
    private var mScrimColor = Color.BLACK
    private var mScrimStartAlpha = 0.8f
    private var mScrimEndAlpha = 0f
    private var mVelocityThreshold = 5f
    private var mDistanceThreshold = 0.25f
    private var mEdgeOnly = false
    private var mEdgeSize = 0.18f
    private var mPartialSlide = false

    private var mPosition = SlidrPosition.LEFT
    private var mListener: SlidrListener? = null

    /***********************************************************************************************
     *
     * Getters
     *
     */

    /**
     * Get the primary color that the slider will interpolate. That is this color is the color
     * of the status bar of the Activity you are returning to
     *
     * @return the primary status bar color
     */
    @get:ColorInt
    val primaryColor: Int
        get() = mColorPrimary

    /**
     * Get the secondary color that the slider will interpolate. That is the color of the Activity
     * that you are making slidable
     *
     * @return the secondary status bar color
     */
    @get:ColorInt
    val secondaryColor: Int
        get() = mColorSecondary

    /**
     * Get the color of the background scrim
     *
     * @return the scrim color integer
     */
    @get:ColorInt
    val scrimColor: Int
        get() = mScrimColor

    /**
     * Get the start alpha value for when the activity is not swiped at all
     *
     * @return the start alpha value (0.0 to 1.0)
     */
    val scrimStartAlpha: Float
        get() = mScrimStartAlpha

    /**
     * Get the end alpha value for when the user almost swipes the activity off the screen
     *
     * @return the end alpha value (0.0 to 1.0)
     */
    val scrimEndAlpha: Float
        get() = mScrimEndAlpha

    /**
     * Get the position of the slidable mechanism for this configuration. This is the position on
     * the screen that the user can swipe the activity away from
     *
     * @return the slider position
     */
    val position: SlidrPosition
        get() = mPosition

    /**
     * Get the touch 'width' to be used in the gesture detection. This value should incorporate with
     * the device's touch slop
     *
     * @return the touch area size
     */
    val touchSize: Float
        get() = mTouchSize

    /**
     * Get the velocity threshold at which the slide action is completed regardless of offset
     * distance of the drag
     *
     * @return the velocity threshold
     */
    val velocityThreshold: Float
        get() = mVelocityThreshold

    /**
     * Get at what % of the screen is the minimum viable distance the activity has to be dragged
     * in-order to be slinged off the screen
     *
     * @return the distant threshold as a percentage of the screen size (width or height)
     */
    val distanceThreshold: Float
        get() = mDistanceThreshold

    /**
     * Get the touch sensitivity set in the [ViewDragHelper] when
     * creating it.
     *
     * @return the touch sensitivity
     */
    val sensitivity: Float
        get() = mSensitivity

    /**
     * Get the slidr listener set by the user to respond to certain events in the sliding
     * mechanism.
     *
     * @return the slidr listener
     */
    val listener: SlidrListener?
        get() = mListener

    /**
     * Has the user configured slidr to only catch at the edge of the screen ?
     *
     * @return true if is edge capture only
     */
    val isEdgeOnly: Boolean
        get() = mEdgeOnly

    /**
     * Get the size of the edge field that is catchable
     *
     * @see .isEdgeOnly
     * @return the size of the edge that is grabable
     */
    fun getEdgeSize(size: Float): Float = mEdgeSize * size

    // MOD: do partial slide
    val isPartialSlide: Boolean
        get() = mPartialSlide

    /***********************************************************************************************
     *
     * Setters
     *
     */

    fun setColorPrimary(colorPrimary: Int) {
        mColorPrimary = colorPrimary
    }

    fun setColorSecondary(colorSecondary: Int) {
        mColorSecondary = colorSecondary
    }

    fun setTouchSize(touchSize: Float) {
        mTouchSize = touchSize
    }

    fun setSensitivity(sensitivity: Float) {
        mSensitivity = sensitivity
    }

    fun setScrimColor(@ColorInt scrimColor: Int) {
        mScrimColor = scrimColor
    }

    fun setScrimStartAlpha(scrimStartAlpha: Float) {
        mScrimStartAlpha = scrimStartAlpha
    }

    fun setScrimEndAlpha(scrimEndAlpha: Float) {
        mScrimEndAlpha = scrimEndAlpha
    }

    fun setVelocityThreshold(velocityThreshold: Float) {
        mVelocityThreshold = velocityThreshold
    }

    fun setDistanceThreshold(distanceThreshold: Float) {
        mDistanceThreshold = distanceThreshold
    }

    /**
     * The Builder for this configuration class. This is the only way to create a
     * configuration
     */
    class Builder {

        private val config = SlidrConfig()

        fun primaryColor(@ColorInt color: Int): Builder {
            config.mColorPrimary = color
            return this
        }

        fun secondaryColor(@ColorInt color: Int): Builder {
            config.mColorSecondary = color
            return this
        }

        fun position(position: SlidrPosition): Builder {
            config.mPosition = position
            return this
        }

        fun touchSize(size: Float): Builder {
            config.mTouchSize = size
            return this
        }

        fun sensitivity(sensitivity: Float): Builder {
            config.mSensitivity = sensitivity
            return this
        }

        fun scrimColor(@ColorInt color: Int): Builder {
            config.mScrimColor = color
            return this
        }

        fun scrimStartAlpha(@FloatRange(from = 0.0, to = 1.0) alpha: Float): Builder {
            config.mScrimStartAlpha = alpha
            return this
        }

        fun scrimEndAlpha(@FloatRange(from = 0.0, to = 1.0) alpha: Float): Builder {
            config.mScrimEndAlpha = alpha
            return this
        }

        fun velocityThreshold(threshold: Float): Builder {
            config.mVelocityThreshold = threshold
            return this
        }

        fun distanceThreshold(@FloatRange(from = 0.1, to = 0.9) threshold: Float): Builder {
            config.mDistanceThreshold = threshold
            return this
        }

        fun edge(flag: Boolean): Builder {
            config.mEdgeOnly = flag
            return this
        }

        fun edgeSize(@FloatRange(from = 0.0, to = 1.0) edgeSize: Float): Builder {
            config.mEdgeSize = edgeSize
            return this
        }

        // MOD: do partial slide
        fun partial(flag: Boolean): Builder {
            config.mPartialSlide = flag
            return this
        }

        fun listener(listener: SlidrListener?): Builder {
            config.mListener = listener
            return this
        }

        fun build(): SlidrConfig {
            return config
        }
    }
}
