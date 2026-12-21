package com.campsite1191.cove.di

import android.content.Context
import com.campsite1191.cove.manager.WatchLaterManager
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent

/**
 * Reaches the watch later manager from the places Hilt can't inject into: the legacy singleton presenters (menus), the
 * video group model, the app dialog util, the hidden video resolver and the application start. They all have a context,
 * and the manager is a singleton of the app graph, so this narrow entry point avoids threading it through every caller
 * between.
 */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface WatchLaterEntryPoint {
    fun watchLaterManager(): WatchLaterManager

    companion object {
        @JvmStatic
        fun from(context: Context?): WatchLaterManager =
            EntryPointAccessors.fromApplication(
                checkNotNull(context) { "No context" }.applicationContext, WatchLaterEntryPoint::class.java
            )
                .watchLaterManager()
    }
}
