package com.campsite1191.cove.di

import android.content.Context
import com.campsite1191.cove.presenter.SettingsCardsPresenter
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent

/**
 * Reaches the settings cards presenter from the places Hilt can't inject into: the settings catalog (an object), the settings
 * presenters (made by their legacy `instance()` accessors), and the modern dialog page (a View). They all have a context, and
 * the presenter is a singleton of the app graph, so this narrow entry point avoids threading it through every caller between.
 */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface SettingsCardsEntryPoint {
    fun settingsCardsPresenter(): SettingsCardsPresenter

    companion object {
        @JvmStatic
        fun from(context: Context): SettingsCardsPresenter =
            EntryPointAccessors.fromApplication(context.applicationContext, SettingsCardsEntryPoint::class.java)
                .settingsCardsPresenter()
    }
}
