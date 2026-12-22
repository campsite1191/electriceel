package com.campsite1191.cove.di

import android.content.Context
import com.campsite1191.cove.config.prefs.MembersData
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent

/**
 * Reaches the Member videos filter settings from the places Hilt can't inject into: the video group model, the video card
 * presenter, the legacy settings presenter, the static members helper and the tests. They all have a context, and the data is
 * a singleton of the app graph, so this narrow entry point avoids threading it through every caller between.
 */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface MembersDataEntryPoint {
    fun membersData(): MembersData

    companion object {
        @JvmStatic
        fun from(context: Context?): MembersData =
            EntryPointAccessors.fromApplication(
                checkNotNull(context) { "No context" }.applicationContext, MembersDataEntryPoint::class.java
            )
                .membersData()
    }
}
