package com.campsite1191.cove.di

import android.content.Context
import com.campsite1191.cove.config.prefs.PlayerTweaksData
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent

/**
 * Reaches the player tweaks from the places Hilt can't inject into: the legacy presenters and activities, the player
 * controllers and views, the static helpers and the tests. They all have a context, and the data is a singleton of the app
 * graph, so this narrow entry point avoids threading it through every caller between.
 */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface PlayerTweaksDataEntryPoint {
    fun playerTweaksData(): PlayerTweaksData

    companion object {
        @JvmStatic
        fun from(context: Context?): PlayerTweaksData =
            EntryPointAccessors.fromApplication(
                checkNotNull(context) { "No context" }.applicationContext, PlayerTweaksDataEntryPoint::class.java
            )
                .playerTweaksData()
    }
}
