package com.campsite1191.cove.di

import android.content.Context
import com.campsite1191.cove.manager.ChildModeManager
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent

/**
 * Reaches the child mode manager from the places Hilt can't inject into: the legacy singleton presenter (channel), the
 * legacy manager (media service) and its static helpers, the player UI controller and the video group model.
 * They all have a context, and the manager is a singleton of the app graph, so this narrow entry point avoids
 * threading it through every caller between.
 */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface ChildModeEntryPoint {
    fun childModeManager(): ChildModeManager

    companion object {
        @JvmStatic
        fun from(context: Context?): ChildModeManager =
            EntryPointAccessors.fromApplication(
                checkNotNull(context) { "No context" }.applicationContext, ChildModeEntryPoint::class.java
            )
                .childModeManager()
    }
}
