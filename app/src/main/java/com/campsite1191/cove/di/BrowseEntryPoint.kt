package com.campsite1191.cove.di

import android.content.Context
import com.campsite1191.cove.presenter.BrowsePresenter
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent

/**
 * Reaches the browse presenter from the places Hilt can't inject into: the view manager, the title view, the loading helper,
 * the legacy singleton presenters (splash, menus, settings, dialogs) and the browse section fragments. They all have a
 * context, and the presenter is a singleton of the app graph, so this narrow entry point avoids threading it through every
 * caller between.
 */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface BrowseEntryPoint {
    fun browsePresenter(): BrowsePresenter

    companion object {
        @JvmStatic
        fun from(context: Context?): BrowsePresenter =
            EntryPointAccessors.fromApplication(
                checkNotNull(context) { "No context" }.applicationContext, BrowseEntryPoint::class.java
            )
                .browsePresenter()
                // The legacy instance(context) accessor also kept the caller's context: the presenter localizes with it while
                // no view is set (its view's activity wins once there is one, see BasePresenter).
                .also { it.context = context }
    }
}
