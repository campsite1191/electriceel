package com.campsite1191.cove.ui.components

import android.content.Context
import android.content.res.ColorStateList
import android.view.View
import android.widget.ProgressBar
import com.campsite1191.cove.R

/**
 * The loading spinner of the Cove interface: the same look and size on every screen.
 */
internal object Spinner {
    fun createView(context: Context, contained: Boolean = false): View = ExpressiveSpinnerView(context, contained)

    fun create(context: Context): ProgressBar {
        val spinner = ProgressBar(context, null, android.R.attr.progressBarStyleLarge)
        apply(spinner)
        return spinner
    }

    /**
     * Restyles an existing spinner (e.g. the one the player creates).
     */
    fun apply(spinner: ProgressBar) {
        val context = spinner.context
        spinner.indeterminateDrawable =
            ProgressBar(context, null, android.R.attr.progressBarStyleLarge).indeterminateDrawable
        spinner.indeterminateTintList = ColorStateList.valueOf(ColorScheme.textPrimary(context))

        val size = context.resources.getDimensionPixelSize(R.dimen.spinner_size)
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
