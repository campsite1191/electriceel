package com.campsite1191.cove.di

import android.content.Context
import com.campsite1191.cove.config.prefs.AiSListFilterData
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent

/**
 * Reaches the AiSList filter settings from the places Hilt can't inject into: the legacy singleton presenters (AiSList
 * settings and quick toggle), the video and channel card presenters, the views and the data saving utility, and the tests.
 * They all have a context, and the data is a singleton of the app graph, so this narrow entry point avoids threading it
 * through every caller between.
 */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface AiSListFilterDataEntryPoint {
    fun aiSListFilterData(): AiSListFilterData

    companion object {
        @JvmStatic
        fun from(context: Context?): AiSListFilterData =
            EntryPointAccessors.fromApplication(
                checkNotNull(context) { "No context" }.applicationContext, AiSListFilterDataEntryPoint::class.java
            )
                .aiSListFilterData()
    }
}
