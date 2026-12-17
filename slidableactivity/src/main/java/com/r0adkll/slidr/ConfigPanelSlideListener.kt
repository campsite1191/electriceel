package com.r0adkll.slidr

import android.app.Activity
import com.r0adkll.slidr.model.SlidrConfig

internal open class ConfigPanelSlideListener(
    activity: Activity,
    private val config: SlidrConfig
) : ColorPanelSlideListener(activity, -1, -1) {

    override fun onStateChanged(state: Int) {
        config.listener?.onSlideStateChanged(state)
    }

    override fun onClosed() {
        if (config.listener?.onSlideClosed() == true) {
            return
        }
        super.onClosed()
    }

    override fun onOpened() {
        config.listener?.onSlideOpened()
    }

    override fun onSlideChange(percent: Float) {
        super.onSlideChange(percent)
        config.listener?.onSlideChange(percent)
    }

    override fun getPrimaryColor(): Int = config.primaryColor

    override fun getSecondaryColor(): Int = config.secondaryColor
}
