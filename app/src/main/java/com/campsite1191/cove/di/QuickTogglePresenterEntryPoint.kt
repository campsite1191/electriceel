package com.campsite1191.cove.di

import android.content.Context
import com.campsite1191.cove.presenter.dialogs.QuickTogglePresenter
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent

/**
 * Reaches the quick toggle presenter from the places Hilt can't inject into: the title view (made from its layout, not by
 * the graph). It has a context, and the presenter is a singleton of the app graph, so this narrow entry point avoids threading
 * it through every caller between.
 */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface QuickTogglePresenterEntryPoint {
    fun quickTogglePresenter(): QuickTogglePresenter

    companion object {
        @JvmStatic
        fun from(context: Context?): QuickTogglePresenter =
            EntryPointAccessors.fromApplication(
                checkNotNull(context) { "No context" }.applicationContext, QuickTogglePresenterEntryPoint::class.java
            )
                .quickTogglePresenter()
                // The legacy instance(context) accessor also kept the caller's context: the presenter localizes with it and
                // its dialogs are made with it (see BasePresenter).
                .also { it.context = context }
    }
}
