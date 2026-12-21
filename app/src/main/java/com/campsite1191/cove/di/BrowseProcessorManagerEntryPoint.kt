package com.campsite1191.cove.di

import android.content.Context
import com.campsite1191.cove.manager.BrowseProcessorManager
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent

/**
 * Reaches the browse processor manager from the playback controllers and their tests, which Hilt can't inject into:
 * each screen takes its own session from the manager (see BrowseProcessorManager.create), and the manager is a
 * singleton of the app graph.
 */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface BrowseProcessorManagerEntryPoint {
    fun browseProcessorManager(): BrowseProcessorManager

    companion object {
        @JvmStatic
        fun from(context: Context?): BrowseProcessorManager =
            EntryPointAccessors.fromApplication(
                checkNotNull(context) { "No context" }.applicationContext, BrowseProcessorManagerEntryPoint::class.java
            )
                .browseProcessorManager()
    }
}
