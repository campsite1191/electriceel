package com.campsite1191.cove.ui.mod.leanback.transition

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ObjectAnimator
import android.animation.TimeInterpolator
import android.graphics.Path
import android.transition.Transition
import android.transition.Transition.TransitionListener
import android.transition.TransitionValues
import android.view.View
import androidx.annotation.RequiresApi
import androidx.leanback.R

/**
 * This class is used by Slide and Explode to create an animator that goes from the start
 * position to the end position. It takes into account the canceled position so that it
 * will not blink out or shift suddenly when the transition is interrupted.
 * @hide
 */
@RequiresApi(21)
internal object TranslationAnimationCreator {

    /**
     * Creates an animator that can be used for x and/or y translations. When interrupted,
     * it sets a tag to keep track of the position so that it may be continued from position.
     *
     * @param view The view being moved. This may be in the overlay for onDisappear.
     * @param values The values containing the view in the view hierarchy.
     * @param viewPosX The x screen coordinate of view
     * @param viewPosY The y screen coordinate of view
     * @param startX The start translation x of view
     * @param startY The start translation y of view
     * @param endX The end translation x of view
     * @param endY The end translation y of view
     * @param interpolator The interpolator to use with this animator.
     * @return An animator that moves from (startX, startY) to (endX, endY) unless there was
     * a previous interruption, in which case it moves from the current position to (endX, endY).
     */
    fun createAnimation(
        view: View,
        values: TransitionValues,
        viewPosX: Int,
        viewPosY: Int,
        startX: Float,
        startY: Float,
        endX: Float,
        endY: Float,
        interpolator: TimeInterpolator,
        transition: Transition
    ): Animator? {
        val terminalX = view.translationX
        val terminalY = view.translationY
        val startPosition = values.view.getTag(R.id.transitionPosition) as IntArray?
        val fromX: Float
        val fromY: Float
        if (startPosition != null) {
            fromX = startPosition[0] - viewPosX + terminalX
            fromY = startPosition[1] - viewPosY + terminalY
        } else {
            fromX = startX
            fromY = startY
        }
        // Initial position is at translation startX, startY, so position is offset by that amount
        val startPosX = viewPosX + Math.round(fromX - terminalX)
        val startPosY = viewPosY + Math.round(fromY - terminalY)

        view.translationX = fromX
        view.translationY = fromY
        if (fromX == endX && fromY == endY) {
            return null
        }
        val path = Path()
        path.moveTo(fromX, fromY)
        path.lineTo(endX, endY)
        val anim = ObjectAnimator.ofFloat(view, View.TRANSLATION_X, View.TRANSLATION_Y, path)

        val listener = TransitionPositionListener(view, values.view, startPosX, startPosY, terminalX, terminalY)
        transition.addListener(listener)
        anim.addListener(listener)
        anim.addPauseListener(listener)
        anim.interpolator = interpolator
        return anim
    }

    private class TransitionPositionListener(
        private val mMovingView: View,
        private val mViewInHierarchy: View,
        startX: Int,
        startY: Int,
        private val mTerminalX: Float,
        private val mTerminalY: Float
    ) : AnimatorListenerAdapter(), TransitionListener {

        private val mStartX = startX - Math.round(mMovingView.translationX)
        private val mStartY = startY - Math.round(mMovingView.translationY)
        private var mTransitionPosition = mViewInHierarchy.getTag(R.id.transitionPosition) as IntArray?
        private var mPausedX = 0f
        private var mPausedY = 0f

        init {
            if (mTransitionPosition != null) {
                mViewInHierarchy.setTag(R.id.transitionPosition, null)
            }
        }

        override fun onAnimationCancel(animation: Animator) {
            val position = mTransitionPosition ?: IntArray(2).also { mTransitionPosition = it }
            position[0] = Math.round(mStartX + mMovingView.translationX)
            position[1] = Math.round(mStartY + mMovingView.translationY)
            mViewInHierarchy.setTag(R.id.transitionPosition, position)
        }

        override fun onAnimationEnd(animator: Animator) {
        }

        override fun onAnimationPause(animator: Animator) {
            mPausedX = mMovingView.translationX
            mPausedY = mMovingView.translationY
            mMovingView.translationX = mTerminalX
            mMovingView.translationY = mTerminalY
        }

        override fun onAnimationResume(animator: Animator) {
            mMovingView.translationX = mPausedX
            mMovingView.translationY = mPausedY
        }

        override fun onTransitionStart(transition: Transition) {
        }

        override fun onTransitionEnd(transition: Transition) {
            mMovingView.translationX = mTerminalX
            mMovingView.translationY = mTerminalY
        }

        override fun onTransitionCancel(transition: Transition) {
        }

        override fun onTransitionPause(transition: Transition) {
        }

        override fun onTransitionResume(transition: Transition) {
        }
    }
}
