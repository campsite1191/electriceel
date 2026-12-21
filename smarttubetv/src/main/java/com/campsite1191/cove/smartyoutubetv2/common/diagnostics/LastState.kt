package com.campsite1191.cove.smartyoutubetv2.common.diagnostics

import android.app.Activity
import android.app.ActivityManager
import android.app.ActivityManager.RunningAppProcessInfo
import android.app.Application
import android.app.ApplicationStartInfo
import android.content.Context
import android.content.SharedPreferences
import android.os.Build
import android.os.Bundle
import android.os.Process
import android.os.SystemClock

import androidx.annotation.Nullable
import androidx.annotation.RequiresApi
import androidx.annotation.VisibleForTesting

import com.campsite1191.cove.sharedutils.rx.RxHelper
import com.campsite1191.cove.smartyoutubetv2.common.utils.Utils

import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

import java.util.LinkedHashSet
import java.util.concurrent.Executor
import java.util.concurrent.Executors

/**
 * What the app was doing, kept for an app exit found on the next start to tell (see AppExits): a kill leaves no record of its own.
 * Saved when the process starts (with what started it, Android 15+), when the activity on top changes its state or goes in or out of
 * picture-in-picture, when a foreground service (e.g. the remote control's) starts or stops, when the player starts or stops playing,
 * and at most every 30 s while a video is loaded. A process killed before any activity showed (e.g. started for a job) says "none".
 * No video id: the exit's record is sent without one. The process before's is kept too: an exit is of a process before this one.
 * Used on the main thread, written on a thread of its own (see sWriter).
 */
class LastState private constructor() {
    internal fun interface PidSource {
        fun get(): Int
    }

    companion object {
        const val SERVICE_REMOTE_CONTROL = "remote_control"
        private const val PREFS = "diagnostics_last_state"
        private const val KEY_CURRENT = "current"
        private const val KEY_PREVIOUS = "previous"
        /**
         * While a video is loaded and nothing changes: what it did minutes before the exit is what it did at it
         */
        @VisibleForTesting
        internal const val MIN_INTERVAL_MS = 30_000L
        private val sServices: MutableSet<String> = LinkedHashSet()
        private var sHasPlayer = false
        private var sIsPlaying = false
        /**
         * The activity on top and its state, e.g. "ModernPlaybackActivity resumed". Null before one is created.
         */
        private var sActivity: String? = null
        private var sActivityName: String? = null
        /**
         * What started the process (Android 15+), e.g. "launcher" or "job". Null when not known.
         */
        private var sStartReason: String? = null
        private var sSavedMs = -1L
        @VisibleForTesting
        @JvmField
        internal
        var sClock: VideoStarts.Clock = VideoStarts.Clock { SystemClock.elapsedRealtime() }
        @VisibleForTesting
        @JvmField
        internal
        var sWallClock: VideoStarts.Clock = VideoStarts.Clock { System.currentTimeMillis() }
        @VisibleForTesting
        @JvmField
        internal
        var sPid: PidSource = PidSource { Process.myPid() }
        /**
         * The saves, in turn, each committed on its thread. Not applied on the main thread: an activity's stop waits for the writes applied
         * till then (Android's QueuedWork), and each stop saves (see ActivityCallbacks). The player's screen stopping waited for a box's
         * slow storage to sync one till the app was called not responding: W1PJ6SBR #32, an ANR. The caller's thread after resetForTesting.
         */
        @VisibleForTesting
        @JvmField
        internal
        var sWriter: Executor = newWriter()

        /**
         * When the process starts (see MainApplication): then each change of the activity on top
         */
        @JvmStatic
        fun onProcessStart(app: Application) {
            app.registerActivityLifecycleCallbacks(ActivityCallbacks(app))
            save(app)

            if (Build.VERSION.SDK_INT >= 35) {
                // A binder call, not on the main thread
                RxHelper.runAsync {
                    val reason = findStartReason(app)

                    if (reason != null) {
                        Utils.post {
                            sStartReason = reason
                            save(app)
                        }
                    }
                }
            }
        }

        /**
         * The state of the activity on top. One that leaves (e.g. stopped once another is resumed) isn't the one on top anymore.
         */
        @VisibleForTesting
        @JvmStatic
        internal fun onActivity(context: Context, name: String, state: String, isLeaving: Boolean) {
            if (isLeaving && name != sActivityName) {
                return
            }

            sActivityName = name
            sActivity = name + " " + state
            save(context)
        }

        @JvmStatic
        fun onServiceStarted(context: Context, service: String) {
            sServices.add(service)
            save(context)
        }

        @JvmStatic
        fun onServiceStopped(context: Context, service: String) {
            sServices.remove(service)
            save(context)
        }

        /**
         * At each check of the playback (see ExoPlayerController#checkHealth), and when the player is released
         *
         * @param hasPlayer a video is loaded
         */
        @JvmStatic
        fun onPlayer(context: Context, hasPlayer: Boolean, isPlaying: Boolean) {
            val isChanged = hasPlayer != sHasPlayer || isPlaying != sIsPlaying
            sHasPlayer = hasPlayer
            sIsPlaying = isPlaying

            if (isChanged || sSavedMs < 0 || sClock.now() - sSavedMs >= MIN_INTERVAL_MS) {
                save(context)
            }
        }

        private fun save(context: Context) {
            try {
                val state = JSONObject()
                state.put("ts", sWallClock.now())
                state.put("pid", sPid.get())
                state.put("services", JSONArray(sServices))
                state.put("player", sHasPlayer)
                state.put("playing", sIsPlaying)
                state.put("activity", sActivity ?: "none")

                val startReason = sStartReason

                if (startReason != null) {
                    state.put("startReason", startReason)
                }

                // How long the process had run: before Android 11 its end isn't told (see AppExits#describePreviousExit), its age and what it
                // did last are all there is (SVSS1QSG: a heap at 250 of 256 MB, and no end recorded)
                state.put("upMs", Math.max(0L, sClock.now() - Process.getStartElapsedRealtime()))
                val runtime = Runtime.getRuntime()
                state.put("heapUsedMb", (runtime.totalMemory() - runtime.freeMemory()) / (1024 * 1024))
                val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager?

                if (activityManager != null) {
                    val memory = ActivityManager.MemoryInfo()
                    activityManager.getMemoryInfo(memory)
                    state.put("availMemMb", memory.availMem / (1024 * 1024))
                }

                // E.g. 125 a foreground service (the remote control), 400 cached
                val process = RunningAppProcessInfo()
                ActivityManager.getMyMemoryState(process)
                state.put("importance", process.importance)

                val app = context.applicationContext
                val json = state.toString()
                val pid = sPid.get()
                sWriter.execute { write(app, json, pid) }
                sSavedMs = sClock.now()
            } catch (e: Exception) {
                android.util.Log.e("LastState", "Can't save: " + e)
            }
        }

        /**
         * On the writer's thread (see sWriter): the current state becomes the previous one when it's another process's
         */
        private fun write(context: Context, state: String, pid: Int) {
            try {
                val prefs = getPrefs(context)
                val editor = prefs.edit()
                val current = parse(prefs.getString(KEY_CURRENT, null))

                if (current != null && current.optInt("pid") != pid) {
                    editor.putString(KEY_PREVIOUS, current.toString())
                }

                // Written here and now: the only writer of these prefs, so no write is left for an activity's stop to wait for
                if (!editor.putString(KEY_CURRENT, state).commit()) {
                    android.util.Log.e("LastState", "Can't save: not written")
                }
            } catch (e: RuntimeException) {
                android.util.Log.e("LastState", "Can't save: " + e)
            }
        }

        private fun newWriter(): Executor {
            return Executors.newSingleThreadExecutor { runnable ->
                val thread = Thread(runnable, "last-state")
                thread.isDaemon = true
                thread
            }
        }

        /**
         * Of the process that exited, saved before it did: however long before, what changes is saved, so it's still what it did (e.g. idle
         * for hours with the remote control's service running). Null with none.
         *
         * @param exitTs wall clock
         */
        @Nullable
        @JvmStatic
        fun find(context: Context, pid: Int, exitTs: Long): JSONObject? {
            val prefs = getPrefs(context)

            for (key in arrayOf(KEY_CURRENT, KEY_PREVIOUS)) {
                val state = parse(prefs.getString(key, null))

                if (state == null || state.optInt("pid", -1) != pid) {
                    continue
                }

                val agoMs = exitTs - state.optLong("ts")

                if (agoMs < 0) {
                    continue
                }

                state.remove("ts")
                state.remove("pid")

                try {
                    state.put("agoMs", agoMs)
                } catch (e: JSONException) {
                    throw IllegalStateException(e)
                }

                return state
            }

            return null
        }

        /**
         * The last state the process before this one saved, with its "ts" (wall clock) and "pid" (see AppExits#describePreviousExit). Null
         * when none was. Any thread.
         */
        @Nullable
        @JvmStatic
        fun findPrevious(context: Context): JSONObject? {
            val prefs = getPrefs(context)
            val pid = sPid.get()

            // The current one is this process's once it saved: the one before moved to the previous one then (see #save)
            for (key in arrayOf(KEY_CURRENT, KEY_PREVIOUS)) {
                val state = parse(prefs.getString(key, null))

                if (state != null && state.optInt("pid", -1) != pid) {
                    return state
                }
            }

            return null
        }

        @Nullable
        private fun parse(json: String?): JSONObject? {
            if (json == null) {
                return null
            }

            try {
                return JSONObject(json)
            } catch (e: JSONException) {
                return null
            }
        }

        private fun getPrefs(context: Context): SharedPreferences {
            return context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        }

        /**
         * What started this process, e.g. "launcher" or "job". Null when it isn't known (before Android 15).
         */
        @Nullable
        private fun findStartReason(context: Context): String? {
            if (Build.VERSION.SDK_INT < 35) {
                return null
            }

            val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager?

            if (activityManager == null) {
                return null
            }

            try {
                for (info in activityManager.getHistoricalProcessStartReasons(1)) {
                    if (info.pid == sPid.get()) {
                        return getStartReasonName(info.reason)
                    }
                }
            } catch (e: RuntimeException) {
                // Not known
            }

            return null
        }

        @RequiresApi(35)
        private fun getStartReasonName(reason: Int): String {
            return when (reason) {
                ApplicationStartInfo.START_REASON_LAUNCHER -> "launcher"
                ApplicationStartInfo.START_REASON_LAUNCHER_RECENTS -> "launcher_recents"
                ApplicationStartInfo.START_REASON_START_ACTIVITY -> "start_activity"
                ApplicationStartInfo.START_REASON_SERVICE -> "service"
                ApplicationStartInfo.START_REASON_BROADCAST -> "broadcast"
                ApplicationStartInfo.START_REASON_JOB -> "job"
                ApplicationStartInfo.START_REASON_CONTENT_PROVIDER -> "content_provider"
                ApplicationStartInfo.START_REASON_BOOT_COMPLETE -> "boot_complete"
                ApplicationStartInfo.START_REASON_ALARM -> "alarm"
                ApplicationStartInfo.START_REASON_PUSH -> "push"
                ApplicationStartInfo.START_REASON_BACKUP -> "backup"
                else -> "other"
            }
        }

        @VisibleForTesting
        @JvmStatic
        internal fun resetForTesting(context: Context) {
            sServices.clear()
            sHasPlayer = false
            sIsPlaying = false
            sActivity = null
            sActivityName = null
            sStartReason = null
            sSavedMs = -1L
            sClock = VideoStarts.Clock { SystemClock.elapsedRealtime() }
            sWallClock = VideoStarts.Clock { System.currentTimeMillis() }
            sPid = PidSource { Process.myPid() }
            // A test reads what was saved right after
            sWriter = Executor { it.run() }
            getPrefs(context).edit().clear().commit()
        }
    }

    /**
     * The states that tell what the user saw: not created or started, which come right before resumed
     */
    private class ActivityCallbacks(context: Context) : Application.ActivityLifecycleCallbacks {
        private val mContext: Context = context.applicationContext

        override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) {
        }

        override fun onActivityStarted(activity: Activity) {
        }

        override fun onActivityResumed(activity: Activity) {
            LastState.onActivity(mContext, activity.javaClass.simpleName, "resumed", false)
            // Its frames are timed while the main thread's holds are watched (see MainThreadHolds#onWindowResumed)
            MainThreadHolds.onWindowResumed(activity.window)
        }

        override fun onActivityPaused(activity: Activity) {
            LastState.onActivity(mContext, activity.javaClass.simpleName, "paused", true)
            MainThreadHolds.onWindowPaused(activity.window)
        }

        override fun onActivityStopped(activity: Activity) {
            LastState.onActivity(mContext, activity.javaClass.simpleName, "stopped", true)
        }

        override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) {
        }

        override fun onActivityDestroyed(activity: Activity) {
            LastState.onActivity(mContext, activity.javaClass.simpleName, "destroyed", true)
        }
    }
}
