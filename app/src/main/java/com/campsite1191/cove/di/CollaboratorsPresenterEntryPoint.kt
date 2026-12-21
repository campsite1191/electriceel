package com.campsite1191.cove.di

import android.content.Context
import com.campsite1191.cove.presenter.dialogs.CollaboratorsPresenter
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent

/**
 * Reaches the collaborators presenter from the places Hilt can't inject into: the playback UI controller (made by the
 * player, not by the graph). It has a context, and the presenter is a singleton of the app graph, so this narrow entry
 * point avoids threading it through every caller between.
 */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface CollaboratorsPresenterEntryPoint {
    fun collaboratorsPresenter(): CollaboratorsPresenter

    companion object {
        @JvmStatic
        fun from(context: Context?): CollaboratorsPresenter =
            EntryPointAccessors.fromApplication(
                checkNotNull(context) { "No context" }.applicationContext, CollaboratorsPresenterEntryPoint::class.java
            )
                .collaboratorsPresenter()
                // The legacy instance(context) accessor also kept the caller's context: the presenter localizes with it and
                // its dialog presenter is set to it (see BasePresenter).
                .also { it.context = context }
    }
}
