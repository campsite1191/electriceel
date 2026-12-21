package com.campsite1191.cove.ui.mod.leanback.misc

import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ProgressBar
import androidx.core.content.ContextCompat
import androidx.leanback.app.BrowseFragment
import androidx.leanback.app.VerticalGridFragment
import com.campsite1191.cove.smartyoutubetv2.common.utils.Utils
import com.campsite1191.cove.R

/**
 * Manager for showing/hiding progress bar widget. This class lets user specify an initial
 * delay after which the progress bar will be shown. This is currently being used in
 * [BrowseFragment] & [VerticalGridFragment] to show [ProgressBar]
 * while the data is being loaded.
 */
class ProgressBarManager {
    private var hideTimeMs = 0L
    private var rootView: ViewGroup? = null
    private var progressBarView: View? = null
    private var enableProgressBar = true
    private var userProvidedProgressBar = false
    private var isShowing = false
    private var position = Gravity.CENTER

    private val showRunnable = Runnable {
        if (!enableProgressBar || (!userProvidedProgressBar && rootView == null)) {
            return@Runnable
        }

        if (isShowing) {
            if (progressBarView == null) {
                progressBarView = createProgressBar(rootView!!, position)
            } else if (userProvidedProgressBar) {
                progressBarView!!.visibility = View.VISIBLE
            }
        }
    }

    private val hideRunnable = Runnable {
        if (userProvidedProgressBar) {
            progressBarView!!.visibility = View.INVISIBLE
        } else if (progressBarView != null) {
            rootView!!.removeView(progressBarView)
            progressBarView = null
        }
    }

    /**
     * Sets the root view on which the progress bar will be attached. This class assumes the
     * root view to be [FrameLayout] in order to position the progress bar widget
     * in the center of the screen.
     *
     * @param rootView view that will contain the progress bar.
     */
    fun setRootView(rootView: ViewGroup?) {
        this.rootView = rootView
    }

    /**
     * Displays the progress bar.
     */
    fun show() {
        if (enableProgressBar) {
            isShowing = true
            Utils.removeCallbacks(hideRunnable)
            Utils.postDelayed(showRunnable, if (System.currentTimeMillis() - hideTimeMs > HIDE_DELAY_MS) SHOW_DELAY_MS else 0)
        }
    }

    /**
     * Hides the progress bar.
     */
    fun hide() {
        hideTimeMs = System.currentTimeMillis()
        isShowing = false
        Utils.removeCallbacks(showRunnable)
        Utils.postDelayed(hideRunnable, HIDE_DELAY_MS)
    }

    fun isShowing(): Boolean {
        return isShowing
    }

    /**
     * Sets a custom view to be shown in place of the default [ProgressBar]. This
     * view must have a parent. Once set, we maintain the visibility property of this view.
     *
     * @param progressBarView custom view that will be shown to indicate progress.
     */
    fun setProgressBarView(progressBarView: View) {
        requireNotNull(progressBarView.parent) { "Must have a parent" }

        this.progressBarView = progressBarView
        this.progressBarView!!.visibility = View.INVISIBLE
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

    fun setPosition(position: Int) {
        this.position = position
    }

    companion object {
        // Default delay for progress bar widget.
        private const val SHOW_DELAY_MS = 500L
        private const val HIDE_DELAY_MS = 50L

        @JvmStatic
        fun setup(manager: androidx.leanback.app.ProgressBarManager, rootView: ViewGroup?) {
            if (rootView != null) {
                manager.setProgressBarView(createProgressBar(rootView, Gravity.CENTER))
            }
        }

        private fun createProgressBar(rootView: ViewGroup, position: Int): View {
            val progressBarView = ProgressBar(rootView.context, null, android.R.attr.progressBarStyleLarge)
            progressBarView.isIndeterminate = true
            progressBarView.indeterminateDrawable =
                ContextCompat.getDrawable(rootView.context, com.campsite1191.cove.smartyoutubetv2.common.R.drawable.progress_large_holo)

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
