package com.campsite1191.cove.di

import android.content.Context
import com.campsite1191.cove.config.settingssearch.SettingsSearchHistory
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent

/**
 * Reaches the settings search history from the places Hilt can't inject into: the settings search bar (made from its views)
 * and its tests. They all have a context, and the history is a singleton of the app graph, so this narrow entry point avoids
 * threading it through every caller between.
 */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface SettingsSearchHistoryEntryPoint {
    fun settingsSearchHistory(): SettingsSearchHistory

    companion object {
        @JvmStatic
        fun from(context: Context?): SettingsSearchHistory =
            EntryPointAccessors.fromApplication(
                checkNotNull(context) { "No context" }.applicationContext,
                SettingsSearchHistoryEntryPoint::class.java
            )
                .settingsSearchHistory()
    }
}
