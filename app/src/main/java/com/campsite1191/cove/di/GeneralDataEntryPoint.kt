package com.campsite1191.cove.di

import android.content.Context
import com.campsite1191.cove.config.prefs.GeneralData
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent

/**
 * Reaches the general settings from the places Hilt can't inject into: views, legacy presenters, static helpers and the
 * base classes of the screens. They all have a context, and the settings are a singleton of the app graph, so this narrow
 * entry point avoids threading them through every caller between.
 */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface GeneralDataEntryPoint {
    fun generalData(): GeneralData

    companion object {
        @JvmStatic
        fun from(context: Context?): GeneralData =
            EntryPointAccessors.fromApplication(
                checkNotNull(context) { "No context" }.applicationContext, GeneralDataEntryPoint::class.java
            )
                .generalData()
    }
}
