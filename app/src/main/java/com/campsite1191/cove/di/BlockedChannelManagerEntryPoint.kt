package com.campsite1191.cove.di

import android.content.Context
import com.campsite1191.cove.manager.BlockedChannelManager
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent

/**
 * Reaches the blocked channel manager from the places Hilt can't inject into: the video group and video models, the hidden
 * video resolver, the blocked channel resolver and the legacy singleton presenters (video menu, collaborators and AiSList
 * report). They all have a context, and the manager is a singleton of the app graph, so this narrow entry point avoids
 * threading it through every caller between.
 */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface BlockedChannelManagerEntryPoint {
    fun blockedChannelManager(): BlockedChannelManager

    companion object {
        @JvmStatic
        fun from(context: Context?): BlockedChannelManager =
            EntryPointAccessors.fromApplication(
                checkNotNull(context) { "No context" }.applicationContext, BlockedChannelManagerEntryPoint::class.java
            )
                .blockedChannelManager()
    }
}
