package com.campsite1191.cove.di

import android.content.Context
import com.campsite1191.cove.config.prefs.AccountsData
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent

/**
 * Reaches the account settings from the places Hilt can't inject into: the legacy settings presenter (AccountSettingsPresenter)
 * and the tests. They all have a context, and the data is a singleton of the app graph, so this narrow entry point avoids
 * threading it through every caller between. Hilt-created callers take it in their constructor instead.
 */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface AccountsDataEntryPoint {
    fun accountsData(): AccountsData

    companion object {
        @JvmStatic
        fun from(context: Context?): AccountsData =
            EntryPointAccessors.fromApplication(
                checkNotNull(context) { "No context" }.applicationContext, AccountsDataEntryPoint::class.java
            )
                .accountsData()
    }
}
