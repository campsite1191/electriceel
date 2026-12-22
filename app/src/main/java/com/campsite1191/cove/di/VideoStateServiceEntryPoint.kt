package com.campsite1191.cove.di

import android.content.Context
import com.campsite1191.cove.playback.models.service.VideoStateService
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent

/**
 * Reaches the video state service from the places Hilt can't inject into: the model classes (video, video group), the
 * player controllers through their base class, the crash restorer and the static helpers. They all have a context, and
 * the service is a singleton of the app graph, so this narrow entry point avoids threading it through every caller
 * between.
 */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface VideoStateServiceEntryPoint {
    fun videoStateService(): VideoStateService

    companion object {
        @JvmStatic
        fun from(context: Context): VideoStateService =
            EntryPointAccessors.fromApplication(context.applicationContext, VideoStateServiceEntryPoint::class.java)
                .videoStateService()
    }
}
