package com.campsite1191.cove.di

import android.app.Application
import android.content.Context
import kotlin.concurrent.thread
import com.campsite1191.cove.util.prefs.GlobalPreferences
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.locks.ReentrantLock
import kotlin.concurrent.withLock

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

    // Process-scoped bridge deliberately retains only the application context.
    companion object {
        @Volatile
        private var contextValue: Application? = null
        private val onInit = CopyOnWriteArrayList<Runnable?>()
        private val onInitLock = ReentrantLock()

        fun from(context: Context?): GlobalPreferences {
            val appContext = checkNotNull(context) { "No context" }.applicationContext as Application
            val preferences = EntryPointAccessors.fromApplication(
                appContext,
                GlobalPreferencesEntryPoint::class.java
            ).globalPreferences()
            updateContext(appContext)
            return preferences
        }

        private fun updateContext(context: Application) {
            (onInitLock).withLock {
                contextValue = context
                if (onInit.isEmpty()) {
                    return
                }
                for (callback in onInit) {
                    thread { callback?.run() } // fix network on main thread exception
                }
                onInit.clear()
            }
        }

        /**
         * The app context once the graph is reached, null before. For the callers that only need a context to reach
         * another entry point and have none of their own.
         */
        fun context(): Context? = contextValue

        fun isInitialized(): Boolean = contextValue != null

        /**
         * Simulates a start before the graph is reached, e.g. for the code that counts an unresolved host as a blocked one.
         */
        @androidx.annotation.VisibleForTesting
        fun clearContextForTesting() {
            (onInitLock).withLock {
                contextValue = null
            }
        }

        /**
         * Runs the callback once the app context is available: the accounts it restores are needed before the app starts.
         */
        fun updateOnInit(callback: Runnable?) {
            (onInitLock).withLock {
                if (contextValue == null) {
                    onInit.add(callback)
                } else {
                    thread { callback?.run() } // fix network on main thread exception
                }
            }
        }
    }
}
