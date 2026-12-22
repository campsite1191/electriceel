package com.campsite1191.cove.di

import android.content.Context
import com.campsite1191.cove.config.prefs.AppPrefs
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent

/**
 * Reaches the app preferences from the places Hilt can't inject into: the base class of the saved settings
 * (DataSaverBase), the static helpers, the models, the legacy presenters and the tests. They all have a context, and
 * the preferences are a singleton of the app graph, so this narrow entry point avoids threading them through every
 * caller between.
 */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface AppPrefsEntryPoint {
    fun appPrefs(): AppPrefs

    companion object {
        @JvmStatic
        fun from(context: Context?): AppPrefs =
            EntryPointAccessors.fromApplication(
                checkNotNull(context) { "No context" }.applicationContext, AppPrefsEntryPoint::class.java
            )
                .appPrefs()
    }
}
