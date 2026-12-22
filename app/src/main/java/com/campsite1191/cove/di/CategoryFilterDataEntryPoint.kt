package com.campsite1191.cove.di

import android.content.Context
import com.campsite1191.cove.config.prefs.CategoryFilterData
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent

/**
 * Reaches the Home category filter settings from the places Hilt can't inject into: the legacy settings presenters, the
 * video card presenter, the video category manager and the tests. They all have a context, and the data belongs to the app
 * graph, so this narrow entry point avoids threading it through every caller between.
 */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface CategoryFilterDataEntryPoint {
    fun categoryFilterData(): Array<CategoryFilterData>

    companion object {
        @JvmStatic
        fun from(context: Context?): Array<CategoryFilterData> =
            EntryPointAccessors.fromApplication(
                checkNotNull(context) { "No context" }.applicationContext, CategoryFilterDataEntryPoint::class.java
            )
                .categoryFilterData()
    }
}
