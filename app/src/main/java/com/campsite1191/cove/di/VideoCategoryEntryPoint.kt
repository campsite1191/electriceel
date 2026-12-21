package com.campsite1191.cove.di

import android.content.Context
import com.campsite1191.cove.manager.VideoCategoryManager
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent

/**
 * Reaches the video category manager from the places Hilt can't inject into: the video group model, the hidden video
 * resolver, the music autoplay manager and the video loader controller. They all have a context, and the manager is a
 * singleton of the app graph, so this narrow entry point avoids threading it through every caller between.
 */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface VideoCategoryEntryPoint {
    fun videoCategoryManager(): VideoCategoryManager

    companion object {
        @JvmStatic
        fun from(context: Context?): VideoCategoryManager =
            EntryPointAccessors.fromApplication(
                checkNotNull(context) { "No context" }.applicationContext, VideoCategoryEntryPoint::class.java
            )
                .videoCategoryManager()
    }
}
