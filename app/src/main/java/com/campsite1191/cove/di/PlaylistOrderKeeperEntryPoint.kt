package com.campsite1191.cove.di

import android.content.Context
import com.campsite1191.cove.manager.PlaylistOrderKeeper
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent

/**
 * Reaches the playlist order keeper from the places Hilt can't inject into: the dialog utilities (static helpers), the
 * legacy video menu presenter and its tests. They all have a context, and the keeper is a singleton of the app graph, so
 * this narrow entry point avoids threading it through every caller between.
 */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface PlaylistOrderKeeperEntryPoint {
    fun playlistOrderKeeper(): PlaylistOrderKeeper

    companion object {
        @JvmStatic
        fun from(context: Context?): PlaylistOrderKeeper =
            EntryPointAccessors.fromApplication(
                checkNotNull(context) { "No context" }.applicationContext, PlaylistOrderKeeperEntryPoint::class.java
            )
                .playlistOrderKeeper()
    }
}
