package com.campsite1191.cove.di

import android.content.Context
import com.campsite1191.cove.config.prefs.InfoCardData
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent

/**
 * Reaches the info cards setting from the places Hilt can't inject into: the player controller, the settings presenter and the
 * tests. They all have a context, and the data is a singleton of the app graph, so this narrow entry point avoids threading it
 * through every caller between.
 */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface InfoCardDataEntryPoint {
    fun infoCardData(): InfoCardData

    companion object {
        @JvmStatic
        fun from(context: Context?): InfoCardData =
            EntryPointAccessors.fromApplication(
                checkNotNull(context) { "No context" }.applicationContext, InfoCardDataEntryPoint::class.java
            )
                .infoCardData()
    }
}
