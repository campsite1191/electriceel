package com.campsite1191.cove.di

import android.content.Context
import com.campsite1191.cove.config.prefs.SentenceSubtitlesData
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent

/**
 * Reaches the sentence subtitles setting from the places Hilt can't inject into: the player's [SentenceSubtitles], built by
 * TvRenderersFactory, the static helpers of AppDialogUtil and the tests. They all have a context, and the data is a
 * singleton of the app graph, so this narrow entry point avoids threading it through every caller between.
 */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface SentenceSubtitlesDataEntryPoint {
    fun sentenceSubtitlesData(): SentenceSubtitlesData

    companion object {
        @JvmStatic
        fun from(context: Context?): SentenceSubtitlesData =
            EntryPointAccessors.fromApplication(
                checkNotNull(context) { "No context" }.applicationContext, SentenceSubtitlesDataEntryPoint::class.java
            )
                .sentenceSubtitlesData()
    }
}
