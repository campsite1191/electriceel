package com.campsite1191.cove.di

import android.content.Context
import com.campsite1191.cove.config.prefs.HiddenPrefs
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent

/**
 * Reaches the hidden preferences from the places Hilt can't inject into: the static helpers of Utils. They have a context,
 * and the preferences are a singleton of the app graph, so this narrow entry point avoids threading them through every
 * caller between. Hilt-created callers take them in their constructor instead.
 */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface HiddenPrefsEntryPoint {
    fun hiddenPrefs(): HiddenPrefs

    companion object {
        @JvmStatic
        fun from(context: Context?): HiddenPrefs =
            EntryPointAccessors.fromApplication(
                checkNotNull(context) { "No context" }.applicationContext, HiddenPrefsEntryPoint::class.java
            )
                .hiddenPrefs()
    }
}
