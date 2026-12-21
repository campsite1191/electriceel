package com.campsite1191.cove.di

import android.content.Context
import com.campsite1191.cove.presenter.KeywordWordsPresenter
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent

/**
 * Reaches the keyword words presenter from the places Hilt can't inject into: the settings presenters (made by their legacy
 * `instance()` accessors). They have a context, and the presenter is a singleton of the app graph, so this narrow entry point
 * avoids threading it through every caller between.
 */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface KeywordWordsEntryPoint {
    fun keywordWordsPresenter(): KeywordWordsPresenter

    companion object {
        @JvmStatic
        fun from(context: Context?): KeywordWordsPresenter =
            EntryPointAccessors.fromApplication(
                checkNotNull(context) { "No context" }.applicationContext, KeywordWordsEntryPoint::class.java
            )
                .keywordWordsPresenter()
                // The legacy instance(context) accessor also kept the caller's context: the presenter localizes with it while
                // no view is set (its view's activity wins once there is one, see BasePresenter).
                .also { it.context = context }
    }
}
