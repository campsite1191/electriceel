package com.campsite1191.cove.di

import android.content.Context
import com.campsite1191.cove.manager.ChannelGroupFilter
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent

/**
 * Reaches the channel group filter from the places Hilt can't inject into: the video group model, whose static helpers
 * build the cards with a context alone. The filter is a singleton of the app graph, so this narrow entry point avoids
 * threading it through every caller between.
 */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface ChannelGroupFilterEntryPoint {
    fun channelGroupFilter(): ChannelGroupFilter

    companion object {
        @JvmStatic
        fun from(context: Context?): ChannelGroupFilter =
            EntryPointAccessors.fromApplication(
                checkNotNull(context) { "No context" }.applicationContext, ChannelGroupFilterEntryPoint::class.java
            )
                .channelGroupFilter()
    }
}
