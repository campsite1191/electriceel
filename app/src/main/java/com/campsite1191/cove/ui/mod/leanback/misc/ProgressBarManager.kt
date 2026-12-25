package com.campsite1191.cove.ui.mod.leanback.misc

import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ProgressBar
import androidx.core.content.ContextCompat
import androidx.core.content.res.getDrawableOrThrow
import com.campsite1191.cove.R
import com.campsite1191.cove.util.Utils

/**
 * Manager for showing/hiding the player's progress bar widget: the bar shows after a short
 * delay and hides shortly after it is told to.
 */
class ProgressBarManager {
    private var rootView: ViewGroup? = null
    private var progressBarView: View? = null
    private var enableProgressBar = true
    private var userProvidedProgressBar = false
    private var isShowing = false
    private var position = Gravity.CENTER

    private val showRunnable: Runnable = showRunnable@{
        if (!enableProgressBar || (!userProvidedProgressBar && rootView == null)) {
            return@showRunnable
        }

        if (isShowing) {
            if (progressBarView == null) {
                progressBarView = createProgressBar(requireNotNull(rootView), position)
            } else if (userProvidedProgressBar) {
                requireNotNull(progressBarView).visibility = View.VISIBLE
            }
        }
    }

    /**
     * Sets the root view on which the progress bar will be attached. This class assumes the
     * root view to be [FrameLayout] in order to position the progress bar widget
     * in the center of the screen.
     *
     * @param rootView view that will contain the progress bar.
     */
    fun updateRootView(rootView: ViewGroup?) {
        this.rootView = rootView
    }

    /**
     * Displays the progress bar.
     */
    fun show() {
        if (enableProgressBar) {
            isShowing = true
            Utils.postDelayed(showRunnable, SHOW_DELAY_MS)
        }
    }

    /**
     * Hides the progress bar.
     */
    fun hide() {
        isShowing = false
        if (userProvidedProgressBar) {
            requireNotNull(progressBarView).visibility = View.INVISIBLE
        } else if (progressBarView != null) {
            rootView?.removeView(progressBarView)
            progressBarView = null
        }
        Utils.removeCallbacks(showRunnable)
    }

    fun isShowing(): Boolean = isShowing

    /**
     * Sets a custom view to be shown in place of the default [ProgressBar]. This
     * view must have a parent. Once set, we maintain the visibility property of this view.
     *
     * @param progressBarView custom view that will be shown to indicate progress.
     */
    fun updateProgressBarView(progressBarView: View) {
        requireNotNull(progressBarView.parent) { "Must have a parent" }

        this.progressBarView = progressBarView
        requireNotNull(this.progressBarView).visibility = View.INVISIBLE
        userProvidedProgressBar = true
    }

    /**
     * Disables progress bar.
     */
    fun disableProgressBar() {
        enableProgressBar = false
    }

    /**
     * Enables progress bar.
     */
    fun enableProgressBar() {
        enableProgressBar = true
    }

    fun updatePosition(position: Int) {
        this.position = position
    }

    companion object {
        // Default delay for progress bar widget.
        private const val SHOW_DELAY_MS = 500L

        fun setup(manager: ProgressBarManager, rootView: ViewGroup?) {
            if (rootView != null) {
                manager.updateProgressBarView(createProgressBar(rootView, Gravity.CENTER))
            }
        }

        private fun createProgressBar(rootView: ViewGroup, position: Int): View {
            val progressBarView = ProgressBar(rootView.context, null, android.R.attr.progressBarStyleLarge)
            progressBarView.isIndeterminate = true
            progressBarView.indeterminateDrawable =
                ContextCompat.getDrawable(rootView.context, com.campsite1191.cove.R.drawable.progress_large_holo)

            val progressBarParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT
            )
            progressBarParams.gravity = position
            rootView.addView(progressBarView, progressBarParams)

            return progressBarView
        }
    }
}
