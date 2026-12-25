package com.campsite1191.cove.di

import android.content.Context
import com.campsite1191.cove.presenter.KeywordWordsPresenter
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent

@EntryPoint
@InstallIn(SingletonComponent::class)
interface KeywordWordsPresenterEntryPoint {
    fun keywordWordsPresenter(): KeywordWordsPresenter

    companion object {
        fun from(context: Context): KeywordWordsPresenter = EntryPointAccessors.fromApplication(
            context.applicationContext,
            KeywordWordsPresenterEntryPoint::class.java
        ).keywordWordsPresenter()
    }
}
