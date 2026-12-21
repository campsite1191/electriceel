package com.campsite1191.cove.di

import android.content.Context
import com.campsite1191.cove.presenter.AppDialogPresenter
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent

/**
 * Reaches the app dialog presenter from the places Hilt can't inject into: the dialog fragment (a platform fragment), the
 * dialog activities, the settings presenters (made by their legacy `instance()` accessors), the menu presenters and providers,
 * the player controllers, the managers, the views and the static helpers (dialog utilities, settings catalog). They all have a
 * context, and the presenter is a singleton of the app graph, so this narrow entry point avoids threading it through every
 * caller between.
 */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface AppDialogEntryPoint {
    fun appDialogPresenter(): AppDialogPresenter

    companion object {
        @JvmStatic
        fun from(context: Context?): AppDialogPresenter =
            EntryPointAccessors.fromApplication(
                checkNotNull(context) { "No context" }.applicationContext, AppDialogEntryPoint::class.java
            )
                .appDialogPresenter()
                // The legacy instance(context) accessor also kept the caller's context: the presenter localizes with it while
                // no view is set (its view's activity wins once there is one, see BasePresenter).
                .also { it.context = context }
    }
}
