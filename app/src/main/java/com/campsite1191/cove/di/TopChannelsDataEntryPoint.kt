package com.campsite1191.cove.di

import android.content.Context
import com.campsite1191.cove.config.prefs.TopChannelsData
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent

/**
 * Reaches the Top channels filter settings from the places Hilt can't inject into: the legacy settings presenters, the video
 * card presenter, the video group and the tests. They all have a context, and the data is a singleton of the app graph, so
 * this narrow entry point avoids threading it through every caller between.
 */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface TopChannelsDataEntryPoint {
    fun topChannelsData(): TopChannelsData

    companion object {
        @JvmStatic
        fun from(context: Context?): TopChannelsData =
            EntryPointAccessors.fromApplication(
                checkNotNull(context) { "No context" }.applicationContext, TopChannelsDataEntryPoint::class.java
            )
                .topChannelsData()
    }
}
