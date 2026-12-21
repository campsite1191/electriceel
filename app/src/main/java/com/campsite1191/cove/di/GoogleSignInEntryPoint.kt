package com.campsite1191.cove.di

import android.content.Context
import com.campsite1191.cove.presenter.GoogleSignInPresenter
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent

/**
 * Reaches the Google sign-in presenter from the one place Hilt can't inject into: the sign-in base presenter, which picks
 * between this sign-in and YouTube's and so can't inject its own subclass. It has a context, and the presenter is a
 * singleton of the app graph, so this narrow entry point avoids threading it through every caller between.
 */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface GoogleSignInEntryPoint {
    fun googleSignInPresenter(): GoogleSignInPresenter

    companion object {
        @JvmStatic
        fun from(context: Context?): GoogleSignInPresenter =
            EntryPointAccessors.fromApplication(
                checkNotNull(context) { "No context" }.applicationContext, GoogleSignInEntryPoint::class.java
            )
                .googleSignInPresenter()
                // The legacy instance(context) accessor also kept the caller's context: the presenter localizes with it while
                // no view is set (its view's activity wins once there is one, see BasePresenter).
                .also { it.context = context }
    }
}
