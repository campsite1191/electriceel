package com.campsite1191.cove.di

import android.content.Context
import com.campsite1191.cove.config.prefs.PlayerData
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent

/**
 * Reaches the player settings from the places Hilt can't inject into: views, legacy presenters, static helpers, base
 * classes and the player's own components. They all have a context, and the settings are a singleton of the app graph, so
 * this narrow entry point avoids threading them through every caller between.
 */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface PlayerDataEntryPoint {
    fun playerData(): PlayerData

    companion object {
        @JvmStatic
        fun from(context: Context?): PlayerData =
            EntryPointAccessors.fromApplication(
                checkNotNull(context) { "No context" }.applicationContext, PlayerDataEntryPoint::class.java
            )
                .playerData()
    }
}
