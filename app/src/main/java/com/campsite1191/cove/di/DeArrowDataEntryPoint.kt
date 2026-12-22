package com.campsite1191.cove.di

import android.content.Context
import com.campsite1191.cove.config.prefs.DeArrowData
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent

/**
 * Reaches the DeArrow settings from the places Hilt can't inject into: the legacy settings presenters and the tests. They all
 * have a context, and the data is a singleton of the app graph, so this narrow entry point avoids threading it through every
 * caller between. Hilt-created callers (DeArrowProcessor) take it in their constructor instead.
 */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface DeArrowDataEntryPoint {
    fun deArrowData(): DeArrowData

    companion object {
        @JvmStatic
        fun from(context: Context?): DeArrowData =
            EntryPointAccessors.fromApplication(
                checkNotNull(context) { "No context" }.applicationContext, DeArrowDataEntryPoint::class.java
            )
                .deArrowData()
    }
}
