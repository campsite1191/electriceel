package com.campsite1191.cove.di

import android.content.Context
import com.campsite1191.cove.config.presenters.settings.SectionFilterSettingsPresenter
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent

/**
 * Reaches the section filter settings presenter from the places Hilt can't inject into: the tests, which build its panels
 * directly. They have a context, and the presenter is a singleton of the app graph, so this narrow entry point avoids
 * threading it through every caller between. Each panel takes the caller's context when it is made, so it localizes as before.
 */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface SectionFilterSettingsPresenterEntryPoint {
    fun sectionFilterSettingsPresenter(): SectionFilterSettingsPresenter

    companion object {
        @JvmStatic
        fun from(context: Context?): SectionFilterSettingsPresenter =
            EntryPointAccessors.fromApplication(
                checkNotNull(context) { "No context" }.applicationContext,
                SectionFilterSettingsPresenterEntryPoint::class.java
            )
                .sectionFilterSettingsPresenter()
    }
}
