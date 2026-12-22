package com.campsite1191.cove.di

import android.content.Context
import com.campsite1191.cove.config.prefs.StreamedData
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent

/**
 * Reaches the Streamed or Live settings from the places Hilt can't inject into: the legacy settings presenters, the title view,
 * the video card presenter, the video group and the tests. They all have a context, and the data is a singleton of the app graph,
 * so this narrow entry point avoids threading it through every caller between.
 */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface StreamedDataEntryPoint {
    fun streamedData(): StreamedData

    companion object {
        @JvmStatic
        fun from(context: Context?): StreamedData =
            EntryPointAccessors.fromApplication(
                checkNotNull(context) { "No context" }.applicationContext, StreamedDataEntryPoint::class.java
            )
                .streamedData()
    }
}
