package com.campsite1191.cove.di

import android.content.Context
import com.campsite1191.cove.presenter.PlaybackPresenter
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent

/**
 * Reaches the playback presenter from the places Hilt can't inject into: the view manager, the player controllers, the
 * legacy singleton presenters (splash, video menu, section menu, video action), the static helpers (dialogs, loading,
 * links), the views (embed player, corner clocks, title bar) and the managers (crash restorer, shown video filter).
 * They all have a context, and the presenter is a singleton of the app graph, so this narrow entry point avoids
 * threading it through every caller between.
 */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface PlaybackEntryPoint {
    fun playbackPresenter(): PlaybackPresenter

    companion object {
        @JvmStatic
        fun from(context: Context): PlaybackPresenter =
            EntryPointAccessors.fromApplication(context.applicationContext, PlaybackEntryPoint::class.java)
                .playbackPresenter()
    }
}
