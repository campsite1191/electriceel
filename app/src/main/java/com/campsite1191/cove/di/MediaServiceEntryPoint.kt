package com.campsite1191.cove.di

import android.content.Context
import com.campsite1191.cove.manager.MediaServiceManager
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent

/**
 * Reaches the media service manager from the places Hilt can't inject into: the legacy singleton presenters (splash,
 * menus, settings, dialogs), the legacy managers (watch later, subscriptions, membership, playlist order, not interested,
 * accounts data) and their static helpers, the player controllers, the views (title view) and the view manager.
 * They all have a context, and the manager is a singleton of the app graph, so this narrow entry point avoids
 * threading it through every caller between.
 */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface MediaServiceEntryPoint {
    fun mediaServiceManager(): MediaServiceManager

    companion object {
        @JvmStatic
        fun from(context: Context?): MediaServiceManager =
            EntryPointAccessors.fromApplication(
                checkNotNull(context) { "No context" }.applicationContext, MediaServiceEntryPoint::class.java
            )
                .mediaServiceManager()
    }
}
