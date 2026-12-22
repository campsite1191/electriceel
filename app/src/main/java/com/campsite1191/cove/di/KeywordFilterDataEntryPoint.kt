package com.campsite1191.cove.di

import android.content.Context
import com.campsite1191.cove.config.prefs.KeywordFilterData
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent

/**
 * Reaches the keyword filter from the places Hilt can't inject into: the video group model, the legacy settings presenter and
 * the tests. They all have a context, and the data is a singleton of the app graph, so this narrow entry point avoids threading
 * it through every caller between. Hilt-created callers (KeywordWordsPresenter) take it in their constructor instead.
 */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface KeywordFilterDataEntryPoint {
    fun keywordFilterData(): KeywordFilterData

    companion object {
        @JvmStatic
        fun from(context: Context?): KeywordFilterData =
            EntryPointAccessors.fromApplication(
                checkNotNull(context) { "No context" }.applicationContext, KeywordFilterDataEntryPoint::class.java
            )
                .keywordFilterData()
    }
}
