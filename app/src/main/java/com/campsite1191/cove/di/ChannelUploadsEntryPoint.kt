package com.campsite1191.cove.di

import android.content.Context
import com.campsite1191.cove.presenter.ChannelUploadsPresenter
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent

/**
 * Reaches the channel uploads presenter from the places Hilt can't inject into: the view manager, the media service manager,
 * the channel uploads resolver, the loading helper and the legacy singleton presenters (browse, video menu, video action,
 * splash). They all have a context, and the presenter is a singleton of the app graph, so this narrow entry point avoids
 * threading it through every caller between.
 */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface ChannelUploadsEntryPoint {
    fun channelUploadsPresenter(): ChannelUploadsPresenter

    companion object {
        @JvmStatic
        fun from(context: Context): ChannelUploadsPresenter =
            EntryPointAccessors.fromApplication(context.applicationContext, ChannelUploadsEntryPoint::class.java)
                .channelUploadsPresenter()
    }
}
