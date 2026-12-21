package com.campsite1191.cove.di

import android.content.Context
import com.campsite1191.cove.manager.HiddenVideoResolver
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent

/**
 * Reaches the hidden video resolver from the places Hilt can't inject into: the video group model, the shown video filter
 * (static helpers) and the legacy channel presenter. They all have a context, and the resolver is a singleton of the app
 * graph, so this narrow entry point avoids threading it through every caller between.
 */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface HiddenVideoResolverEntryPoint {
    fun hiddenVideoResolver(): HiddenVideoResolver

    companion object {
        @JvmStatic
        fun from(context: Context?): HiddenVideoResolver =
            EntryPointAccessors.fromApplication(
                checkNotNull(context) { "No context" }.applicationContext, HiddenVideoResolverEntryPoint::class.java
            )
                .hiddenVideoResolver()
    }
}
