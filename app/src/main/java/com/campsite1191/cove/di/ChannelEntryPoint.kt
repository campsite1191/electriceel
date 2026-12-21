package com.campsite1191.cove.di

import android.content.Context
import com.campsite1191.cove.presenter.ChannelPresenter
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent

/**
 * Reaches the channel presenter from the places Hilt can't inject into: the view manager, the loading helper, the media
 * service manager, the player UI controller, the channel uploads menu and the legacy singleton presenters (browse, splash).
 * They all have a context, and the presenter is a singleton of the app graph, so this narrow entry point avoids threading it
 * through every caller between.
 */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface ChannelEntryPoint {
    fun channelPresenter(): ChannelPresenter

    companion object {
        @JvmStatic
        fun from(context: Context?): ChannelPresenter =
            EntryPointAccessors.fromApplication(
                checkNotNull(context) { "No context" }.applicationContext, ChannelEntryPoint::class.java
            )
                .channelPresenter()
                // The legacy instance(context) accessor also kept the caller's context: the presenter localizes with it while
                // no view is set (its view's activity wins once there is one, see BasePresenter).
                .also { it.context = context }
    }
}
