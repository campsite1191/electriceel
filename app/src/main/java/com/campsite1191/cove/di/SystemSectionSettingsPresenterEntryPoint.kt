package com.campsite1191.cove.di

import android.content.Context
import com.campsite1191.cove.config.presenters.settings.SystemSectionSettingsPresenter
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent

/**
 * Reaches the System section presenter from the places Hilt can't inject into: the settings catalog and the settings screen
 * (through AppDataSourceManager, a legacy singleton). They have a context, and the presenter is a singleton of the app graph, so
 * this narrow entry point avoids threading it through every caller between.
 */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface SystemSectionSettingsPresenterEntryPoint {
    fun systemSectionSettingsPresenter(): SystemSectionSettingsPresenter

    companion object {
        @JvmStatic
        fun from(context: Context): SystemSectionSettingsPresenter =
            EntryPointAccessors.fromApplication(
                context.applicationContext, SystemSectionSettingsPresenterEntryPoint::class.java
            )
                .systemSectionSettingsPresenter()
    }
}
