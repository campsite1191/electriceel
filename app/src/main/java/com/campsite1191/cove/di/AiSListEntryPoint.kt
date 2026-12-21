package com.campsite1191.cove.di

import android.content.Context
import com.campsite1191.cove.manager.AiSListManager
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent

/**
 * Reaches the AiSList manager from the places Hilt can't inject into: the video group and video models, the hidden video
 * resolver, the blocked channel manager and the legacy singleton presenters (AiSList settings and report, quick toggle).
 * They all have a context, and the manager is a singleton of the app graph, so this narrow entry point avoids threading it
 * through every caller between.
 */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface AiSListEntryPoint {
    fun aiSListManager(): AiSListManager

    companion object {
        @JvmStatic
        fun from(context: Context?): AiSListManager =
            EntryPointAccessors.fromApplication(
                checkNotNull(context) { "No context" }.applicationContext, AiSListEntryPoint::class.java
            )
                .aiSListManager()
    }
}
