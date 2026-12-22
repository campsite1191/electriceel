package com.campsite1191.cove.di

import android.content.Context
import com.campsite1191.cove.config.prefs.EndScreenData
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent

/**
 * Reaches the end screen setting from the places Hilt can't inject into: the player controller, the settings presenter and the
 * tests. They all have a context, and the data is a singleton of the app graph, so this narrow entry point avoids threading it
 * through every caller between.
 */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface EndScreenDataEntryPoint {
    fun endScreenData(): EndScreenData

    companion object {
        @JvmStatic
        fun from(context: Context?): EndScreenData =
            EntryPointAccessors.fromApplication(
                checkNotNull(context) { "No context" }.applicationContext, EndScreenDataEntryPoint::class.java
            )
                .endScreenData()
    }
}
