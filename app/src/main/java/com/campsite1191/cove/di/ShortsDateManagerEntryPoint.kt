package com.campsite1191.cove.di

import android.content.Context
import com.campsite1191.cove.manager.ShortsDateManager
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent

/**
 * Reaches the shorts date manager from the places Hilt can't inject into: the video group model (static helpers) and its tests.
 * They all have a context, and the manager is a singleton of the app graph, so this narrow entry point avoids threading it
 * through every caller between.
 */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface ShortsDateManagerEntryPoint {
    fun shortsDateManager(): ShortsDateManager

    companion object {
        @JvmStatic
        fun from(context: Context?): ShortsDateManager =
            EntryPointAccessors.fromApplication(
                checkNotNull(context) { "No context" }.applicationContext, ShortsDateManagerEntryPoint::class.java
            )
                .shortsDateManager()
    }
}
