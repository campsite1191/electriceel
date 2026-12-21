package com.campsite1191.cove.di

import android.content.Context
import com.campsite1191.cove.presenter.dialogs.AmazonBridgePresenter
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent

/**
 * Reaches the Amazon bridge presenter from the places Hilt can't inject into: the settings presenters (made by their legacy
 * `instance()` accessors). They have a context, and the presenter is a singleton of the app graph, so this narrow entry
 * point avoids threading it through every caller between.
 */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface AmazonBridgePresenterEntryPoint {
    fun amazonBridgePresenter(): AmazonBridgePresenter

    companion object {
        @JvmStatic
        fun from(context: Context?): AmazonBridgePresenter =
            EntryPointAccessors.fromApplication(
                checkNotNull(context) { "No context" }.applicationContext, AmazonBridgePresenterEntryPoint::class.java
            )
                .amazonBridgePresenter()
                // The legacy instance(context) accessor also kept the caller's context: the bridge installs from it and the
                // presenter localizes with it (see BasePresenter).
                .also { it.context = context }
    }
}
