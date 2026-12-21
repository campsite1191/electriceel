package com.campsite1191.cove.di

import android.content.Context
import com.campsite1191.cove.presenter.YTSignInPresenter
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent

/**
 * Reaches the YouTube sign-in presenter from the places Hilt can't inject into: the sign-in base presenter (which picks
 * between this sign-in and Google's, so it can't inject its own subclass), the error models and the account settings
 * presenter. They have a context, and the presenter is a singleton of the app graph, so this narrow entry point avoids
 * threading it through every caller between.
 */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface YTSignInEntryPoint {
    fun ytSignInPresenter(): YTSignInPresenter

    companion object {
        @JvmStatic
        fun from(context: Context?): YTSignInPresenter =
            EntryPointAccessors.fromApplication(
                checkNotNull(context) { "No context" }.applicationContext, YTSignInEntryPoint::class.java
            )
                .ytSignInPresenter()
                // The legacy instance(context) accessor also kept the caller's context: the presenter localizes with it while
                // no view is set (its view's activity wins once there is one, see BasePresenter).
                .also { it.context = context }
    }
}
