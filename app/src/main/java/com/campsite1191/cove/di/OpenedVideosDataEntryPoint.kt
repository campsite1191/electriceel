package com.campsite1191.cove.di

import android.content.Context
import com.campsite1191.cove.config.prefs.OpenedVideosData
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent

/**
 * Reaches the Hide videos you've opened setting from the places Hilt can't inject into: the legacy settings presenter, the title
 * view, the video group and the tests. They all have a context, and the data is a singleton of the app graph, so this narrow entry
 * point avoids threading it through every caller between.
 */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface OpenedVideosDataEntryPoint {
    fun openedVideosData(): OpenedVideosData

    companion object {
        @JvmStatic
        fun from(context: Context?): OpenedVideosData =
            EntryPointAccessors.fromApplication(
                checkNotNull(context) { "No context" }.applicationContext, OpenedVideosDataEntryPoint::class.java
            )
                .openedVideosData()
    }
}
