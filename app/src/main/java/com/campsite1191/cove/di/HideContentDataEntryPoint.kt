package com.campsite1191.cove.di

import android.content.Context
import com.campsite1191.cove.config.prefs.HideContentData
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent

/**
 * Reaches the hidden content from the places Hilt can't inject into: the legacy settings presenter, the title view, the
 * category filter data and the tests. They all have a context, and the data is a singleton of the app graph, so this narrow
 * entry point avoids threading it through every caller between.
 */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface HideContentDataEntryPoint {
    fun hideContentData(): HideContentData

    companion object {
        @JvmStatic
        fun from(context: Context?): HideContentData =
            EntryPointAccessors.fromApplication(
                checkNotNull(context) { "No context" }.applicationContext, HideContentDataEntryPoint::class.java
            )
                .hideContentData()
    }
}
