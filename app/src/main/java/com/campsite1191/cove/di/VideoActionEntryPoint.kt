package com.campsite1191.cove.di

import android.content.Context
import com.campsite1191.cove.presenter.dialogs.VideoActionPresenter
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent

/**
 * Reaches the video action presenter from the places Hilt can't inject into: the player controllers (made by the playback
 * presenter). They have a context, and the presenter is a singleton of the app graph, so this narrow entry point avoids
 * threading it through every caller between.
 */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface VideoActionEntryPoint {
    fun videoActionPresenter(): VideoActionPresenter

    companion object {
        @JvmStatic
        fun from(context: Context?): VideoActionPresenter =
            EntryPointAccessors.fromApplication(
                checkNotNull(context) { "No context" }.applicationContext, VideoActionEntryPoint::class.java
            )
                .videoActionPresenter()
                // The legacy instance(context) accessor also kept the caller's context: the presenter localizes with it and
                // shows its loading in the caller's activity while no view is set (see BasePresenter).
                .also { it.context = context }
    }
}
