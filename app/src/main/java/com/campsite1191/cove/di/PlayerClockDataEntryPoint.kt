package com.campsite1191.cove.di

import android.content.Context
import com.campsite1191.cove.config.prefs.PlayerClockData
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent

/**
 * Reaches the corner clocks setting from the places Hilt can't inject into: the player controller, the settings presenter and
 * the tests. They all have a context, and the data is a singleton of the app graph, so this narrow entry point avoids threading
 * it through every caller between.
 */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface PlayerClockDataEntryPoint {
    fun playerClockData(): PlayerClockData

    companion object {
        @JvmStatic
        fun from(context: Context?): PlayerClockData =
            EntryPointAccessors.fromApplication(
                checkNotNull(context) { "No context" }.applicationContext, PlayerClockDataEntryPoint::class.java
            )
                .playerClockData()
    }
}
