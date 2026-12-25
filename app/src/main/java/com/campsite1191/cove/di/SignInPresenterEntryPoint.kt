package com.campsite1191.cove.di

import android.content.Context
import com.campsite1191.cove.presenter.SignInPresenter
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent

@EntryPoint
@InstallIn(SingletonComponent::class)
interface SignInPresenterEntryPoint {
    fun signInPresenter(): SignInPresenter

    companion object {
        fun from(context: Context): SignInPresenter = EntryPointAccessors.fromApplication(
            context.applicationContext,
            SignInPresenterEntryPoint::class.java
        ).signInPresenter()
    }
}
