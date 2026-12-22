package com.campsite1191.cove.di

import android.content.Context
import com.campsite1191.cove.config.prefs.OldVideosData
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent

/**
 * Reaches the Hide videos older than settings from the places Hilt can't inject into: the legacy settings presenter, the title
 * view, the old video filter and the tests. They all have a context, and the data is a singleton of the app graph, so this narrow
 * entry point avoids threading it through every caller between.
 */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface OldVideosDataEntryPoint {
    fun oldVideosData(): OldVideosData

    companion object {
        @JvmStatic
        fun from(context: Context?): OldVideosData =
            EntryPointAccessors.fromApplication(
                checkNotNull(context) { "No context" }.applicationContext, OldVideosDataEntryPoint::class.java
            )
                .oldVideosData()
    }
}
