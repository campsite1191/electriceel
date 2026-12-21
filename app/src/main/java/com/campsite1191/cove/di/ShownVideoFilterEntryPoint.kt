package com.campsite1191.cove.di

import android.content.Context
import com.campsite1191.cove.manager.ShownVideoFilter
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent

/**
 * Reaches the shown video filter from the places Hilt can't inject into: the views (modern grid), the legacy presenters
 * (base presenter, quick toggle), the models (shelf list), the abstract fragments (rows, grid) and the application start.
 * They all have a context, and the filter is a singleton of the app graph, so this narrow entry point avoids threading it
 * through every caller between.
 */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface ShownVideoFilterEntryPoint {
    fun shownVideoFilter(): ShownVideoFilter

    companion object {
        @JvmStatic
        fun from(context: Context?): ShownVideoFilter =
            EntryPointAccessors.fromApplication(
                checkNotNull(context) { "No context" }.applicationContext, ShownVideoFilterEntryPoint::class.java
            )
                .shownVideoFilter()
    }
}
