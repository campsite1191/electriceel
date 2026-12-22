package com.campsite1191.cove.di

import android.content.Context
import com.campsite1191.cove.config.prefs.SponsorBlockData
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent

/**
 * Reaches the SponsorBlock settings from the places Hilt can't inject into: the settings presenter, the player controllers
 * (they aren't Hilt-created, and injecting the data into them could cycle back to the player) and the tests. They all have a
 * context, and the data is a singleton of the app graph, so this narrow entry point avoids threading it through every caller
 * between.
 */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface SponsorBlockDataEntryPoint {
    fun sponsorBlockData(): SponsorBlockData

    companion object {
        @JvmStatic
        fun from(context: Context?): SponsorBlockData =
            EntryPointAccessors.fromApplication(
                checkNotNull(context) { "No context" }.applicationContext, SponsorBlockDataEntryPoint::class.java
            )
                .sponsorBlockData()
    }
}
