package com.campsite1191.cove.di

import android.content.Context
import com.campsite1191.cove.presenter.dialogs.AccountSelectionPresenter
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent

/**
 * Reaches the account selection presenter from the places Hilt can't inject into: the title view, the legacy singleton
 * presenters (splash, YouTube sign-in) and their menu and settings presenters. They all have a context, and the presenter is
 * a singleton of the app graph, so this narrow entry point avoids threading it through every caller between.
 */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface AccountSelectionEntryPoint {
    fun accountSelectionPresenter(): AccountSelectionPresenter

    companion object {
        @JvmStatic
        fun from(context: Context?): AccountSelectionPresenter =
            EntryPointAccessors.fromApplication(
                checkNotNull(context) { "No context" }.applicationContext, AccountSelectionEntryPoint::class.java
            )
                .accountSelectionPresenter()
                // The legacy instance(context) accessor also kept the caller's context: the presenter localizes with it while
                // no view is set (its view's activity wins once there is one, see BasePresenter).
                .also { it.context = context }
    }
}
