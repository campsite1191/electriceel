package com.campsite1191.cove.di

import android.content.Context
import com.campsite1191.cove.presenter.WebBrowserPresenter
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent

/**
 * Reaches the web browser presenter from [com.campsite1191.cove.util.Utils.openLink], a static helper that only has a
 * context: threading the presenter through its callers (playback controllers, settings presenters) would touch many call
 * sites for one link open. The presenter is a singleton of the app graph, the same one the browser fragment gets
 * injected.
 */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface WebBrowserEntryPoint {
    fun webBrowserPresenter(): WebBrowserPresenter

    companion object {
        @JvmStatic
        fun from(context: Context): WebBrowserPresenter =
            EntryPointAccessors.fromApplication(context.applicationContext, WebBrowserEntryPoint::class.java)
                .webBrowserPresenter()
    }
}
