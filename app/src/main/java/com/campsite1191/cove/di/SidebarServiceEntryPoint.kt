package com.campsite1191.cove.di

import android.content.Context
import com.campsite1191.cove.presenter.service.SidebarService
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent

/**
 * Reaches the sidebar from the places Hilt can't inject into: the legacy presenters, made by their `instance()` accessors, and
 * the menu providers. They have a context, and the sidebar is a singleton of the app graph, so this narrow entry point avoids
 * threading it through every caller between.
 */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface SidebarServiceEntryPoint {
    fun sidebarService(): SidebarService

    companion object {
        @JvmStatic
        fun from(context: Context?): SidebarService =
            EntryPointAccessors.fromApplication(
                checkNotNull(context) { "No context" }.applicationContext, SidebarServiceEntryPoint::class.java
            )
                .sidebarService()
    }
}
