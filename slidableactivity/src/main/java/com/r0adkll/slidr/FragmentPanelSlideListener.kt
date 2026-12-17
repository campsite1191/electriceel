package com.r0adkll.slidr

import android.view.View
import androidx.fragment.app.FragmentActivity
import com.r0adkll.slidr.model.SlidrConfig
import com.r0adkll.slidr.widget.SliderPanel

internal open class FragmentPanelSlideListener(
    private val view: View,
    private val config: SlidrConfig
) : SliderPanel.OnPanelSlideListener {

    override fun onStateChanged(state: Int) {
        config.listener?.onSlideStateChanged(state)
    }

    override fun onClosed() {
        if (config.listener?.onSlideClosed() == true) {
            return
        }

        // Ensure that we are attached to a FragmentActivity
        val context = view.context
        if (context is FragmentActivity) {
            if (context.supportFragmentManager.backStackEntryCount == 0) {
                context.finish()
                context.overridePendingTransition(0, 0)
            } else {
                context.supportFragmentManager.popBackStack()
            }
        }
    }

    override fun onOpened() {
        config.listener?.onSlideOpened()
    }

    override fun onSlideChange(percent: Float) {
        config.listener?.onSlideChange(percent)
    }
}
