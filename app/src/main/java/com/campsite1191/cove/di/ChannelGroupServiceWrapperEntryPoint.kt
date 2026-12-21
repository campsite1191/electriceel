package com.campsite1191.cove.di

import android.content.Context
import com.campsite1191.cove.presenter.dialogs.menu.providers.channelgroup.ChannelGroupServiceWrapper
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent

/**
 * Reaches the subscription group service from the places Hilt can't inject into: the legacy settings presenter, the context
 * menu manager and its providers, and the tests. They all have a context, and the service is a singleton of the app graph, so
 * this narrow entry point avoids threading it through every caller between.
 */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface ChannelGroupServiceWrapperEntryPoint {
    fun channelGroupService(): ChannelGroupServiceWrapper

    companion object {
        @JvmStatic
        fun from(context: Context?): ChannelGroupServiceWrapper =
            EntryPointAccessors.fromApplication(
                checkNotNull(context) { "No context" }.applicationContext, ChannelGroupServiceWrapperEntryPoint::class.java
            )
                .channelGroupService()
    }
}
