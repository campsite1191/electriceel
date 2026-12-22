package com.campsite1191.cove.di

import android.content.Context
import com.campsite1191.cove.config.prefs.FilterExclusionData
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent

/**
 * Reaches the filter exclusions from the places Hilt can't inject into: the settings presenters, VideoGroup and the tests.
 * They all have a context, and the data is a singleton of the app graph, so this narrow entry point avoids threading it
 * through every caller between.
 */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface FilterExclusionDataEntryPoint {
    fun filterExclusionData(): FilterExclusionData

    companion object {
        @JvmStatic
        fun from(context: Context?): FilterExclusionData =
            EntryPointAccessors.fromApplication(
                checkNotNull(context) { "No context" }.applicationContext, FilterExclusionDataEntryPoint::class.java
            )
                .filterExclusionData()
    }
}
