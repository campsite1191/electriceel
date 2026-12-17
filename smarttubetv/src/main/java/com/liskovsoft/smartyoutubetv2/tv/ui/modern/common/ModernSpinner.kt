package com.liskovsoft.smartyoutubetv2.tv.ui.modern.common

import android.content.Context
import android.content.res.ColorStateList
import android.view.ViewGroup
import android.widget.ProgressBar
import com.liskovsoft.smartyoutubetv2.tv.R

/**
 * The loading spinner of the modern interface: the same look and size on every screen.
 */
object ModernSpinner {
    @JvmStatic
    fun create(context: Context): ProgressBar {
        val spinner = ProgressBar(context, null, android.R.attr.progressBarStyleLarge)
        apply(spinner)
        return spinner
    }

    /**
     * Restyles an existing spinner (e.g. the one the player creates).
     */
    @JvmStatic
    fun apply(spinner: ProgressBar) {
        val context = spinner.context
        spinner.indeterminateDrawable =
            ProgressBar(context, null, android.R.attr.progressBarStyleLarge).indeterminateDrawable
        spinner.indeterminateTintList = ColorStateList.valueOf(ModernColorScheme.textPrimary(context))

        val size = context.resources.getDimensionPixelSize(R.dimen.modern_spinner_size)
        val params = spinner.layoutParams

        if (params != null) {
            params.width = size
            params.height = size
            spinner.layoutParams = params
        } else {
            spinner.minimumWidth = size
            spinner.minimumHeight = size
        }
    }
}
