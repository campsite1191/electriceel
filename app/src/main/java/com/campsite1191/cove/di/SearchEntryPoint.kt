package com.campsite1191.cove.di

import android.content.Context
import com.campsite1191.cove.presenter.SearchPresenter
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent

/**
 * Reaches the search presenter from the places Hilt can't inject into: the view manager, the player controllers, the
 * legacy singleton presenters (splash, video action), the loading helper and the abstract activity base. They all have a
 * context, and the presenter is a singleton of the app graph, so this narrow entry point avoids threading it through
 * every caller between.
 */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface SearchEntryPoint {
    fun searchPresenter(): SearchPresenter

    companion object {
        @JvmStatic
        fun from(context: Context): SearchPresenter =
            EntryPointAccessors.fromApplication(context.applicationContext, SearchEntryPoint::class.java)
                .searchPresenter()
    }
}
