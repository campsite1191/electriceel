package com.campsite1191.cove.di

import android.content.Context
import com.campsite1191.cove.config.prefs.HiddenVideosData
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent

/**
 * Reaches the hidden videos from the places Hilt can't inject into: the video group model and the static helpers of the
 * menu presenter. They all have a context, and the data is a singleton of the app graph, so this narrow entry point avoids
 * threading it through every caller between.
 */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface HiddenVideosEntryPoint {
    fun hiddenVideosData(): HiddenVideosData

    companion object {
        @JvmStatic
        fun from(context: Context?): HiddenVideosData =
            EntryPointAccessors.fromApplication(
                checkNotNull(context) { "No context" }.applicationContext, HiddenVideosEntryPoint::class.java
            )
                .hiddenVideosData()
    }
}
