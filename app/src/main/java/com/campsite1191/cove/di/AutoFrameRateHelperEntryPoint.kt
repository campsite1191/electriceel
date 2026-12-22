package com.campsite1191.cove.di

import android.content.Context
import com.campsite1191.cove.playback.autoframerate.AutoFrameRateHelper
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent

/**
 * Reaches the auto frame rate helper from the places Hilt can't inject into: the player controller, the mode sync
 * manager and the legacy views. They all have a context, and the helper is a singleton of the app graph, so this narrow
 * entry point avoids threading it through every caller between.
 */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface AutoFrameRateHelperEntryPoint {
    fun autoFrameRateHelper(): AutoFrameRateHelper

    companion object {
        @JvmStatic
        fun from(context: Context): AutoFrameRateHelper =
            EntryPointAccessors.fromApplication(context.applicationContext, AutoFrameRateHelperEntryPoint::class.java)
                .autoFrameRateHelper()
    }
}
