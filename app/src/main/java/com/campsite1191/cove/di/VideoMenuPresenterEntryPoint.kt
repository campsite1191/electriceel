package com.campsite1191.cove.di

import android.content.Context
import com.campsite1191.cove.presenter.dialogs.menu.VideoMenuPresenter
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent

/**
 * Reaches the video menu presenter from the places Hilt can't inject into: the player controllers (made by the playback
 * presenter, and subclassed by tests with no arguments). They have a context, and the presenter is a singleton of the app
 * graph, so this narrow entry point avoids threading it through every caller between.
 */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface VideoMenuPresenterEntryPoint {
    fun videoMenuPresenter(): VideoMenuPresenter

    companion object {
        @JvmStatic
        fun from(context: Context?): VideoMenuPresenter =
            EntryPointAccessors.fromApplication(
                checkNotNull(context) { "No context" }.applicationContext, VideoMenuPresenterEntryPoint::class.java
            )
                .videoMenuPresenter()
                // The legacy instance(context) accessor also kept the caller's context: the presenter localizes with it and
                // its menu providers make their dialogs with it (see BasePresenter).
                .also { it.context = context }
    }
}
