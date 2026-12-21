package com.campsite1191.cove.di

import android.content.Context
import com.campsite1191.cove.manager.NotInterestedManager
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent

/**
 * Reaches the not interested manager from the places Hilt can't inject into: the video group model (static helpers),
 * the legacy video menu presenter and its tests. They all have a context, and the manager is a singleton of the app
 * graph, so this narrow entry point avoids threading it through every caller between.
 */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface NotInterestedManagerEntryPoint {
    fun notInterestedManager(): NotInterestedManager

    companion object {
        @JvmStatic
        fun from(context: Context?): NotInterestedManager =
            EntryPointAccessors.fromApplication(
                checkNotNull(context) { "No context" }.applicationContext, NotInterestedManagerEntryPoint::class.java
            )
                .notInterestedManager()
    }
}
