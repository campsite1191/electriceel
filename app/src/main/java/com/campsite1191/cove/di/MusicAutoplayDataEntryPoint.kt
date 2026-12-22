package com.campsite1191.cove.di

import android.content.Context
import com.campsite1191.cove.config.prefs.MusicAutoplayData
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent

/**
 * Reaches the music autoplay setting from the places Hilt can't inject into: the settings presenter and the tests.
 * They all have a context, and the data is a singleton of the app graph, so this narrow entry point avoids threading it
 * through every caller between.
 */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface MusicAutoplayDataEntryPoint {
    fun musicAutoplayData(): MusicAutoplayData

    companion object {
        @JvmStatic
        fun from(context: Context?): MusicAutoplayData =
            EntryPointAccessors.fromApplication(
                checkNotNull(context) { "No context" }.applicationContext, MusicAutoplayDataEntryPoint::class.java
            )
                .musicAutoplayData()
    }
}
