package com.campsite1191.cove.di

import android.content.Context
import com.campsite1191.cove.config.presenters.settings.SearchSettingsPresenter
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent

/**
 * Reaches the search settings presenter from the places Hilt can't inject into: the Search section card presenter (made by
 * its legacy `instance()` accessor). It has a context, and the presenter is a singleton of the app graph, so this narrow entry
 * point avoids threading it through every caller between.
 */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface SearchSettingsPresenterEntryPoint {
    fun searchSettingsPresenter(): SearchSettingsPresenter

    companion object {
        @JvmStatic
        fun from(context: Context?): SearchSettingsPresenter =
            EntryPointAccessors.fromApplication(
                checkNotNull(context) { "No context" }.applicationContext, SearchSettingsPresenterEntryPoint::class.java
            )
                .searchSettingsPresenter()
                // The legacy instance(context) accessor also kept the caller's context: the presenter localizes and shows
                // its dialogs with it while no view is set (its view's activity wins once there is one, see BasePresenter).
                .also { it.context = context }
    }
}
