package com.campsite1191.cove.di

import android.content.Context
import com.campsite1191.cove.config.prefs.HomeRowsData
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent

/**
 * Reaches the Home rows from the places Hilt can't inject into: the legacy settings presenter, the base class of the menu
 * presenters, and the tests. They all have a context, and the data is a singleton of the app graph, so this narrow entry
 * point avoids threading it through every caller between.
 */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface HomeRowsDataEntryPoint {
    fun homeRowsData(): HomeRowsData

    companion object {
        @JvmStatic
        fun from(context: Context?): HomeRowsData =
            EntryPointAccessors.fromApplication(
                checkNotNull(context) { "No context" }.applicationContext, HomeRowsDataEntryPoint::class.java
            )
                .homeRowsData()
    }
}
