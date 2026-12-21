package com.campsite1191.cove.di

import android.content.Context
import com.campsite1191.cove.presenter.SplashPresenter
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent

/**
 * Reaches the splash presenter from the places Hilt can't inject into: the utility helpers and the view manager. They have a
 * context, and the presenter is a singleton of the app graph, so this narrow entry point avoids threading it through every
 * caller between.
 */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface SplashEntryPoint {
    fun splashPresenter(): SplashPresenter

    companion object {
        @JvmStatic
        fun from(context: Context?): SplashPresenter =
            EntryPointAccessors.fromApplication(
                checkNotNull(context) { "No context" }.applicationContext, SplashEntryPoint::class.java
            )
                .splashPresenter()
    }
}
