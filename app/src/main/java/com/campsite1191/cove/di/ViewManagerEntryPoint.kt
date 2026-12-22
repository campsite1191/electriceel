package com.campsite1191.cove.di

import android.content.Context
import com.campsite1191.cove.view.ViewManager
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent

/**
 * Reaches the view manager from the places Hilt can't inject into: the activities' base classes (MotherActivity,
 * BasePlayerController), the presenters' base class and the static helpers (view utilities, loading, dialogs, crash
 * restorer) and views. They all have a context, and the view manager is a singleton of the app graph, so this narrow
 * entry point avoids threading it through every caller between.
 */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface ViewManagerEntryPoint {
    fun viewManager(): ViewManager

    companion object {
        @JvmStatic
        fun from(context: Context): ViewManager =
            EntryPointAccessors.fromApplication(context.applicationContext, ViewManagerEntryPoint::class.java)
                .viewManager()
    }
}
