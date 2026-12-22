package com.campsite1191.cove.di

import android.content.Context
import com.campsite1191.cove.config.prefs.CaptionStylesData
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent

/**
 * Reaches the caption styles setting from the places Hilt can't inject into: the subtitle manager, the settings dialog and
 * the tests. They all have a context, and the data is a singleton of the app graph, so this narrow entry point avoids
 * threading it through every caller between.
 */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface CaptionStylesDataEntryPoint {
    fun captionStylesData(): CaptionStylesData

    companion object {
        @JvmStatic
        fun from(context: Context?): CaptionStylesData =
            EntryPointAccessors.fromApplication(
                checkNotNull(context) { "No context" }.applicationContext, CaptionStylesDataEntryPoint::class.java
            )
                .captionStylesData()
    }
}
