package com.campsite1191.cove.di

import android.content.Context
import com.campsite1191.cove.config.presenters.settings.PlayerSectionSettingsPresenter
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent

/**
 * Reaches the Player section presenter from the places Hilt can't inject into: the settings catalog and the settings screen
 * (through AppDataSourceManager, a legacy singleton). They have a context, and the presenter is a singleton of the app graph, so
 * this narrow entry point avoids threading it through every caller between.
 */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface PlayerSectionSettingsPresenterEntryPoint {
    fun playerSectionSettingsPresenter(): PlayerSectionSettingsPresenter

    companion object {
        @JvmStatic
        fun from(context: Context?): PlayerSectionSettingsPresenter =
            EntryPointAccessors.fromApplication(
                checkNotNull(context) { "No context" }.applicationContext,
                PlayerSectionSettingsPresenterEntryPoint::class.java
            )
                .playerSectionSettingsPresenter()
                // The legacy instance(context) accessor also kept the caller's context: the presenter localizes and shows
                // its dialogs with it while no view is set (its view's activity wins once there is one, see BasePresenter).
                .also { it.context = context }
    }
}
