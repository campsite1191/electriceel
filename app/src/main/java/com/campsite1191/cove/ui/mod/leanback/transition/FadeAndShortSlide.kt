/*
 * Copyright (C) 2015 The Android Open Source Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package com.campsite1191.cove.ui.mod.leanback.transition

import android.animation.Animator
import android.animation.AnimatorSet
import android.animation.TimeInterpolator
import android.content.Context
import android.graphics.Rect
import android.transition.Fade
import android.transition.Transition
import android.transition.TransitionValues
import android.transition.Visibility
import android.util.AttributeSet
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.animation.DecelerateInterpolator
import androidx.annotation.RequiresApi

/**
 * Execute horizontal slide of 1/4 width and fade (to workaround bug 23718734)
 * @hide
 */
@RequiresApi(21)
class FadeAndShortSlide : Visibility {

    var distance: Float = -1f

    private lateinit var mSlideCalculator: CalculateSlide
    private var mFade: Visibility = Fade()

    private abstract class CalculateSlide {

        /** Returns the translation X value for view when it goes out of the scene */
        open fun getGoneX(t: FadeAndShortSlide, sceneRoot: ViewGroup, view: View, position: IntArray): Float {
            return view.translationX
        }

        /** Returns the translation Y value for view when it goes out of the scene */
        open fun getGoneY(t: FadeAndShortSlide, sceneRoot: ViewGroup, view: View, position: IntArray): Float {
            return view.translationY
        }
    }

    private fun getHorizontalDistance(sceneRoot: ViewGroup): Float {
        return if (distance >= 0) distance else (sceneRoot.width / 4).toFloat()
    }

    private fun getVerticalDistance(sceneRoot: ViewGroup): Float {
        return if (distance >= 0) distance else (sceneRoot.height / 4).toFloat()
    }

    private companion object {
        private val sDecelerate: TimeInterpolator = DecelerateInterpolator()
        // private static final TimeInterpolator sAccelerate = new AccelerateInterpolator();
        private const val PROPNAME_SCREEN_POSITION = "android:fadeAndShortSlideTransition:screenPosition"

        val sCalculateStart: CalculateSlide = object : CalculateSlide() {
            override fun getGoneX(t: FadeAndShortSlide, sceneRoot: ViewGroup, view: View, position: IntArray): Float {
                val isRtl = sceneRoot.layoutDirection == View.LAYOUT_DIRECTION_RTL
                return if (isRtl) {
                    view.translationX + t.getHorizontalDistance(sceneRoot)
                } else {
                    view.translationX - t.getHorizontalDistance(sceneRoot)
                }
            }
        }

        val sCalculateEnd: CalculateSlide = object : CalculateSlide() {
            override fun getGoneX(t: FadeAndShortSlide, sceneRoot: ViewGroup, view: View, position: IntArray): Float {
                val isRtl = sceneRoot.layoutDirection == View.LAYOUT_DIRECTION_RTL
                return if (isRtl) {
                    view.translationX - t.getHorizontalDistance(sceneRoot)
                } else {
                    view.translationX + t.getHorizontalDistance(sceneRoot)
                }
            }
        }

        val sCalculateStartEnd: CalculateSlide = object : CalculateSlide() {
            override fun getGoneX(t: FadeAndShortSlide, sceneRoot: ViewGroup, view: View, position: IntArray): Float {
                val viewCenter = position[0] + view.width / 2
                sceneRoot.getLocationOnScreen(position)
                val center = t.epicenter
                val sceneRootCenter = if (center == null) position[0] + sceneRoot.width / 2 else center.centerX()
                return if (viewCenter < sceneRootCenter) {
                    view.translationX - t.getHorizontalDistance(sceneRoot)
                } else {
                    view.translationX + t.getHorizontalDistance(sceneRoot)
                }
            }
        }

        val sCalculateBottom: CalculateSlide = object : CalculateSlide() {
            override fun getGoneY(t: FadeAndShortSlide, sceneRoot: ViewGroup, view: View, position: IntArray): Float {
                return view.translationY + t.getVerticalDistance(sceneRoot)
            }
        }

        val sCalculateTop: CalculateSlide = object : CalculateSlide() {
            override fun getGoneY(t: FadeAndShortSlide, sceneRoot: ViewGroup, view: View, position: IntArray): Float {
                return view.translationY - t.getVerticalDistance(sceneRoot)
            }
        }
    }

    private val sCalculateTopBottom: CalculateSlide = object : CalculateSlide() {
        override fun getGoneY(t: FadeAndShortSlide, sceneRoot: ViewGroup, view: View, position: IntArray): Float {
            val viewCenter = position[1] + view.height / 2
            sceneRoot.getLocationOnScreen(position)
            val center = epicenter
            val sceneRootCenter = if (center == null) position[1] + sceneRoot.height / 2 else center.centerY()
            return if (viewCenter < sceneRootCenter) {
                view.translationY - t.getVerticalDistance(sceneRoot)
            } else {
                view.translationY + t.getVerticalDistance(sceneRoot)
            }
        }
    }

    constructor() : this(Gravity.START)

    constructor(slideEdge: Int) : super() {
        setSlideEdge(slideEdge)
    }

    constructor(context: Context, attrs: AttributeSet?) : super(context, attrs) {
        val a = context.obtainStyledAttributes(attrs, androidx.leanback.R.styleable.lbSlide)
        val edge = a.getInt(androidx.leanback.R.styleable.lbSlide_lb_slideEdge, Gravity.START)
        setSlideEdge(edge)
        a.recycle()
    }

    override fun setEpicenterCallback(epicenterCallback: Transition.EpicenterCallback?) {
        mFade.setEpicenterCallback(epicenterCallback)
        super.setEpicenterCallback(epicenterCallback)
    }

    private fun captureValues(transitionValues: TransitionValues) {
        val view = transitionValues.view
        val position = IntArray(2)
        view.getLocationOnScreen(position)
        transitionValues.values[PROPNAME_SCREEN_POSITION] = position
    }

    override fun captureStartValues(transitionValues: TransitionValues) {
        mFade.captureStartValues(transitionValues)
        super.captureStartValues(transitionValues)
        captureValues(transitionValues)
    }

    override fun captureEndValues(transitionValues: TransitionValues) {
        mFade.captureEndValues(transitionValues)
        super.captureEndValues(transitionValues)
        captureValues(transitionValues)
    }

    fun setSlideEdge(slideEdge: Int) {
        when (slideEdge) {
            Gravity.START -> mSlideCalculator = sCalculateStart
            Gravity.END -> mSlideCalculator = sCalculateEnd
            Gravity.START or Gravity.END -> mSlideCalculator = sCalculateStartEnd
            Gravity.TOP -> mSlideCalculator = sCalculateTop
            Gravity.BOTTOM -> mSlideCalculator = sCalculateBottom
            Gravity.TOP or Gravity.BOTTOM -> mSlideCalculator = sCalculateTopBottom
            else -> throw IllegalArgumentException("Invalid slide direction")
        }
    }

    override fun onAppear(
        sceneRoot: ViewGroup,
        view: View,
        startValues: TransitionValues?,
        endValues: TransitionValues?
    ): Animator? {
        if (endValues == null) {
            return null
        }
        if (sceneRoot === view) {
            // workaround b/25375640, avoid run animation on sceneRoot
            return null
        }
        val position = endValues.values[PROPNAME_SCREEN_POSITION] as IntArray
        val left = position[0]
        val top = position[1]
        val endX = view.translationX
        val startX = mSlideCalculator.getGoneX(this, sceneRoot, view, position)
        val endY = view.translationY
        val startY = mSlideCalculator.getGoneY(this, sceneRoot, view, position)
        val slideAnimator = TranslationAnimationCreator.createAnimation(
            view, endValues, left, top, startX, startY, endX, endY, sDecelerate, this
        )
        val fadeAnimator = mFade.onAppear(sceneRoot, view, startValues, endValues)
        if (slideAnimator == null) {
            return fadeAnimator
        } else if (fadeAnimator == null) {
            return slideAnimator
        }
        val set = AnimatorSet()
        set.play(slideAnimator).with(fadeAnimator)

        return set
    }

    override fun onDisappear(
        sceneRoot: ViewGroup,
        view: View,
        startValues: TransitionValues?,
        endValues: TransitionValues?
    ): Animator? {
        if (startValues == null) {
            return null
        }
        if (sceneRoot === view) {
            // workaround b/25375640, avoid run animation on sceneRoot
            return null
        }
        val position = startValues.values[PROPNAME_SCREEN_POSITION] as IntArray
        val left = position[0]
        val top = position[1]
        val startX = view.translationX
        val endX = mSlideCalculator.getGoneX(this, sceneRoot, view, position)
        val startY = view.translationY
        val endY = mSlideCalculator.getGoneY(this, sceneRoot, view, position)
        val slideAnimator = TranslationAnimationCreator.createAnimation(
            view, startValues, left, top, startX, startY, endX, endY, sDecelerate, /* sAccelerate */ this
        )
        val fadeAnimator = mFade.onDisappear(sceneRoot, view, startValues, endValues)
        if (slideAnimator == null) {
            return fadeAnimator
        } else if (fadeAnimator == null) {
            return slideAnimator
        }
        val set = AnimatorSet()
        set.play(slideAnimator).with(fadeAnimator)

        return set
    }

    override fun addListener(listener: Transition.TransitionListener): Transition {
        mFade.addListener(listener)
        return super.addListener(listener)
    }

    override fun removeListener(listener: Transition.TransitionListener): Transition {
        mFade.removeListener(listener)
        return super.removeListener(listener)
    }

    override fun clone(): Transition {
        val clone = super.clone() as FadeAndShortSlide
        clone.mFade = mFade.clone() as Visibility
        return clone
    }
}
