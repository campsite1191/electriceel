package com.campsite1191.cove.di

import android.content.Context
import com.campsite1191.cove.config.prefs.WatchLaterData
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent

/**
 * Reaches the Watch later filter settings from the places Hilt can't inject into: the legacy settings presenters, the title
 * view, the video card presenter and the tests. They all have a context, and the data is a singleton of the app graph, so
 * this narrow entry point avoids threading it through every caller between.
 */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface WatchLaterDataEntryPoint {
    fun watchLaterData(): WatchLaterData

    companion object {
        @JvmStatic
        fun from(context: Context?): WatchLaterData =
            EntryPointAccessors.fromApplication(
                checkNotNull(context) { "No context" }.applicationContext, WatchLaterDataEntryPoint::class.java
            )
                .watchLaterData()
    }
}
