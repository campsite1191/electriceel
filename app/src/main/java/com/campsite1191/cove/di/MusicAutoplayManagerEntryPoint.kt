package com.campsite1191.cove.di

import android.content.Context
import com.campsite1191.cove.manager.MusicAutoplayManager
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent

/**
 * Reaches the music autoplay manager from the places Hilt can't inject into: the player controllers, the app dialog
 * helper and its test. They all have a context, and the manager is a singleton of the app graph, so this narrow entry
 * point avoids threading it through every caller between.
 */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface MusicAutoplayManagerEntryPoint {
    fun musicAutoplayManager(): MusicAutoplayManager

    companion object {
        @JvmStatic
        fun from(context: Context?): MusicAutoplayManager =
            EntryPointAccessors.fromApplication(
                checkNotNull(context) { "No context" }.applicationContext, MusicAutoplayManagerEntryPoint::class.java
            )
                .musicAutoplayManager()
    }
}
