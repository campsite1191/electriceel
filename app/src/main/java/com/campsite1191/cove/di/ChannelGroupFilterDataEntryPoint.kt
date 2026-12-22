package com.campsite1191.cove.di

import android.content.Context
import com.campsite1191.cove.config.prefs.ChannelGroupFilterData
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent

/**
 * Reaches the channel group filter settings from the places Hilt can't inject into: the video group model, whose static helpers
 * build the cards with a context alone, the legacy settings presenter, the title view and the tests. They all have a context,
 * and the data is a singleton of the app graph, so this narrow entry point avoids threading it through every caller between.
 */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface ChannelGroupFilterDataEntryPoint {
    fun channelGroupFilterData(): ChannelGroupFilterData

    companion object {
        @JvmStatic
        fun from(context: Context?): ChannelGroupFilterData =
            EntryPointAccessors.fromApplication(
                checkNotNull(context) { "No context" }.applicationContext, ChannelGroupFilterDataEntryPoint::class.java
            )
                .channelGroupFilterData()
    }
}
