package com.campsite1191.cove.di

import android.content.Context
import com.campsite1191.cove.config.prefs.BlockedChannelData
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent

/**
 * Reaches the blocked channel list from the places Hilt can't inject into: the video and video group models, the data saving
 * utility and the tests. They all have a context, and the data is a singleton of the app graph, so this narrow entry point
 * avoids threading it through every caller between.
 */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface BlockedChannelDataEntryPoint {
    fun blockedChannelData(): BlockedChannelData

    companion object {
        @JvmStatic
        fun from(context: Context?): BlockedChannelData =
            EntryPointAccessors.fromApplication(
                checkNotNull(context) { "No context" }.applicationContext, BlockedChannelDataEntryPoint::class.java
            )
                .blockedChannelData()
    }
}
