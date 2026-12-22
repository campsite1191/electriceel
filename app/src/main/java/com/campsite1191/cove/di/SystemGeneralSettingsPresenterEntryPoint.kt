package com.campsite1191.cove.di

import android.content.Context
import com.campsite1191.cove.config.presenters.settings.SystemGeneralSettingsPresenter
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent

/**
 * Reaches the system general settings presenter from the places Hilt can't inject into: the System section presenter (made by
 * its legacy `instance()` accessor). It has a context, and the presenter is a singleton of the app graph, so this narrow entry
 * point avoids threading it through every caller between.
 */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface SystemGeneralSettingsPresenterEntryPoint {
    fun systemGeneralSettingsPresenter(): SystemGeneralSettingsPresenter

    companion object {
        @JvmStatic
        fun from(context: Context): SystemGeneralSettingsPresenter =
            EntryPointAccessors.fromApplication(
                context.applicationContext, SystemGeneralSettingsPresenterEntryPoint::class.java
            )
                .systemGeneralSettingsPresenter()
    }
}
