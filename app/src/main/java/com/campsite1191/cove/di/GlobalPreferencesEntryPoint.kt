package com.campsite1191.cove.di

import android.content.Context
import com.campsite1191.cove.util.prefs.GlobalPreferences
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import java.util.concurrent.CopyOnWriteArrayList

/**
 * Reaches the app-wide preferences from the places Hilt can't inject into: the media models (VideoGroup, Video), the static
 * helpers and caches, the legacy media service singletons and the tests. They all run after the app is initialized but most
 * of them have no context to hand, so this narrow entry point keeps the app context once the graph is reached.
 *
 * The [context] bridge is temporary: as each caller gets a context of its own (or becomes injectable) it should take
 * GlobalPreferences from the graph instead, and the bridge can go.
 */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface GlobalPreferencesEntryPoint {
    fun globalPreferences(): GlobalPreferences

    companion object {
        @Volatile
        private var sContext: Context? = null
        private val sOnInit = CopyOnWriteArrayList<Runnable?>()

        @JvmStatic
        fun from(context: Context?): GlobalPreferences {
            val appContext = checkNotNull(context) { "No context" }.applicationContext
            val preferences = EntryPointAccessors.fromApplication(
                appContext, GlobalPreferencesEntryPoint::class.java
            ).globalPreferences()
            setContext(appContext)
            return preferences
        }

        private fun setContext(context: Context) {
            synchronized(sOnInit) {
                sContext = context
                if (sOnInit.isEmpty()) {
                    return
                }
                for (callback in sOnInit) {
                    Thread(callback).start() // fix network on main thread exception
                }
                sOnInit.clear()
            }
        }

        /**
         * The app context once the graph is reached, null before. For the callers that only need a context to reach
         * another entry point and have none of their own.
         */
        @JvmStatic
        fun context(): Context? = sContext

        @JvmStatic
        fun isInitialized(): Boolean = sContext != null

        /**
         * Simulates a start before the graph is reached, e.g. for the code that counts an unresolved host as a blocked one.
         */
        @androidx.annotation.VisibleForTesting
        @JvmStatic
        fun clearContextForTesting() {
            synchronized(sOnInit) {
                sContext = null
            }
        }

        /**
         * Runs the callback once the app context is available: the accounts it restores are needed before the app starts.
         */
        @JvmStatic
        fun setOnInit(callback: Runnable?) {
            synchronized(sOnInit) {
                if (sContext == null) {
                    sOnInit.add(callback)
                } else {
                    Thread(callback).start() // fix network on main thread exception
                }
            }
        }
    }
}
