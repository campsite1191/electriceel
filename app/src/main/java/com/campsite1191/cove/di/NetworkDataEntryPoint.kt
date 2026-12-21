package com.campsite1191.cove.di

import android.content.Context
import com.campsite1191.cove.config.prefs.NetworkData
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent

/**
 * Reaches the network settings from the places Hilt can't inject into: the proxy helper (an object) and the legacy
 * settings presenter. They all have a context, and the settings are a singleton of the app graph, so this narrow entry
 * point avoids threading them through every caller between.
 */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface NetworkDataEntryPoint {
    fun networkData(): NetworkData

    companion object {
        @JvmStatic
        fun from(context: Context?): NetworkData =
            EntryPointAccessors.fromApplication(
                checkNotNull(context) { "No context" }.applicationContext, NetworkDataEntryPoint::class.java
            )
                .networkData()
    }
}
