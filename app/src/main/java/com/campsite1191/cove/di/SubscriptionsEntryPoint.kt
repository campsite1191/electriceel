package com.campsite1191.cove.di

import android.content.Context
import com.campsite1191.cove.manager.SubscriptionsManager
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent

/**
 * Reaches the subscriptions manager from the places Hilt can't inject into: the subscription group filter, the channel
 * uploads resolver, the hidden video resolver, the channel group service and menu, the legacy presenters and the playback
 * UI controller. They all have a context, and the manager is a singleton of the app graph, so this narrow entry point
 * avoids threading it through every caller between.
 */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface SubscriptionsEntryPoint {
    fun subscriptionsManager(): SubscriptionsManager

    companion object {
        @JvmStatic
        fun from(context: Context?): SubscriptionsManager =
            EntryPointAccessors.fromApplication(
                checkNotNull(context) { "No context" }.applicationContext, SubscriptionsEntryPoint::class.java
            )
                .subscriptionsManager()
    }
}
