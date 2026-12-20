package com.campsite1191.cove.smartyoutubetv2.common.diagnostics

import android.app.ActivityManager
import android.app.ActivityManager.RunningAppProcessInfo
import android.app.ApplicationExitInfo
import android.content.Context
import android.content.SharedPreferences
import android.os.Build.VERSION

import androidx.annotation.RequiresApi
import androidx.annotation.VisibleForTesting

import com.campsite1191.cove.smartyoutubetv2.common.prefs.DebuggingData

import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

import java.io.BufferedReader
import java.io.IOException
import java.io.InputStreamReader
import java.nio.charset.StandardCharsets
import java.util.regex.Pattern

/**
 * The app dying, to the player failure log: a crash when it happens, and on Android 11+ the ANRs, native crashes and kills for
 * memory Android kept, found on the next start
 */
object AppExits {
    const val KIND_CRASH = "crash"
    const val KIND_APP_EXIT = "app_exit"

    /**
     * How the process before ended, before Android 11: not told (see #describePreviousExit)
     */
    internal const val REASON_NOT_TOLD = "not_told"
    private const val MAX_EXITS = 16

    /**
     * Apart at most: processes that went together
     */
    private const val SAME_EXIT_MS = 5_000L

    /**
     * Of a thread of an ANR's traces, the main one or the one holding the lock it waits for. A longer one keeps its first and last lines:
     * the frames that tell how the work got there (e.g. a pool's rejection handler) are deep, 30 lines left them out.
     */
    internal const val MAX_TRACE_LINES = 100
    internal const val TRACE_TAIL_LINES = 30
    private const val MAX_TRACE_BYTES = 256 * 1024

    /**
     * "- waiting to lock <0x053c914c> (a java.lang.Object) held by thread 37": the thread's tid
     */
    private val LOCK_HOLDER = Pattern.compile("held by thread (\\d+)")

    /**
     * Where the newest exit recorded is kept (see getLastSeenTs)
     */
    private const val PREFS = "app_exits"
    private const val KEY_LAST_SEEN_TS = "last_seen_ts"

    /**
     * How the process before this one ended, as Android kept it (see #findPreviousExit): its reason, description, ts (wall clock) and
     * importance. Null till it's found, or when it isn't known. Written once, by #recordNew or by the run's first video start, whichever
     * looks first (see #describePreviousExit); read on the main thread.
     */
    @Volatile
    private var sPreviousExit: JSONObject? = null

    /**
     * Under sPreviousExitLock: #findPreviousExit runs once a process
     */
    private var sIsPreviousExitSearched = false

    /**
     * Its own lock, not the class's: #recordNew holds that one while it reads an ANR's traces, and the main thread mustn't wait for them
     */
    private val sPreviousExitLock = Any()

    /**
     * From the app's uncaught exception handler: written before it returns, with what's still in memory. Never throws.
     */
    @JvmStatic
    fun recordCrash(context: Context, thread: Thread, error: Throwable) {
        try {
            FormatAttempts.flush(context, true)
            PlayerFailure.create(context, KIND_CRASH)
                .videoId(FormatAttempts.getVideoId())
                .error(error)
                .detail("thread", thread.getName())
                .recordNow()
        } catch (e: Throwable) {
            // The crash goes on as it would
        }
    }

    /**
     * The exits since the last start (Android 11+), each once. Not on the main thread: an ANR's traces are read.
     */
    @JvmStatic
    @Synchronized
    fun recordNew(context: Context) {
        if (VERSION.SDK_INT < 30) {
            return
        }

        try {
            recordNewExits(context)
        } catch (e: RuntimeException) {
            android.util.Log.e("PlayerFailure", "Can't read the app exits: $e")
        }
    }

    @RequiresApi(30)
    private fun recordNewExits(context: Context) {
        val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager?

        if (activityManager == null) {
            return
        }

        try {
            findPreviousExit(context, activityManager)
        } catch (e: RuntimeException) {
            // The exits are recorded without it
            android.util.Log.e("PlayerFailure", "Can't read the previous exit: $e")
        }

        val lastSeen = getLastSeenTs(context)
        var newest = lastSeen
        val exits = activityManager.getHistoricalProcessExitReasons(context.getPackageName(), 0, MAX_EXITS)

        // Newest first: recorded oldest first
        for (i in exits.size - 1 downTo 0) {
            val exit = exits[i]

            if (exit.timestamp <= lastSeen) {
                continue
            }

            newest = Math.max(newest, exit.timestamp)

            // A Java crash was recorded when it happened (see recordCrash); the user closing it or the app updating isn't a failure
            val reason = getReasonName(exit.reason) ?: continue

            // Android closing a cached app to make room: nobody was using it. With the low memory killer's reports, its kills are
            // low_memory ones.
            if (isReclaimed(exit) || isOfMainExit(context, exit, exits)) {
                continue
            }

            val failure = PlayerFailure.create(context, KIND_APP_EXIT)
                .at(exit.timestamp)
                .withoutState()
                .detail("reason", reason)
                .detail("description", Scrubber.scrub(exit.description))
                .detail("process", exit.processName)
                .detail("foreground", exit.importance <= RunningAppProcessInfo.IMPORTANCE_FOREGROUND_SERVICE)
                // E.g. 400 cached, 125 a foreground service (background playback, the remote control)
                .detail("importance", exit.importance)
                // The signal of a "signaled" one (9: killed)
                .detail("status", exit.status)
                // Without it the low memory killer's kills are "signaled" ones
                .detail("lowMemoryKillReport", ActivityManager.isLowMemoryKillReportSupported())
                .detail("pssMb", exit.pss / 1024)
                .detail("rssMb", exit.rss / 1024)

            if (exit.reason == ApplicationExitInfo.REASON_ANR) {
                addTraces(failure, exit)
            }

            // What it was doing (e.g. the remote control's service running, a video playing): Android doesn't say
            val lastState = LastState.find(context, exit.pid, exit.timestamp)

            // Taken back while idle, as a cached one is: nobody was using it
            if (isIdleReclaimed(exit, lastState)) {
                continue
            }

            if (lastState != null) {
                failure.detail("lastState", lastState)
            }

            failure.record()
        }

        if (newest > lastSeen) {
            setLastSeenTs(context, newest)
        }
    }

    /**
     * The exit of the process before this one (see LastState#findPrevious), whatever its reason: the ones not recorded as failures too
     * (the user's, the app's own, a cached kill), for the run's first video start (see #describePreviousExit). Once a process.
     */
    @RequiresApi(30)
    private fun findPreviousExit(context: Context, activityManager: ActivityManager) {
        synchronized(sPreviousExitLock) {
            if (sIsPreviousExitSearched) {
                return
            }

            sIsPreviousExitSearched = true
            findPreviousExitOnce(context, activityManager)
        }
    }

    @RequiresApi(30)
    private fun findPreviousExitOnce(context: Context, activityManager: ActivityManager) {
        val previous = LastState.findPrevious(context) ?: return
        val pid = previous.optInt("pid", 0)

        if (pid <= 0) {
            return
        }

        val exits = activityManager.getHistoricalProcessExitReasons(context.getPackageName(), pid, 1)

        // Its pid may be another's since: the exit is after its last state was saved
        if (exits.isEmpty() || exits[0].timestamp < previous.optLong("ts", 0)) {
            return
        }

        val exit = exits[0]

        try {
            val result = JSONObject()
            result.put("reason", getAnyReasonName(exit.reason))
            result.put("description", Scrubber.scrub(exit.description))
            result.put("ts", exit.timestamp)
            // E.g. 100 foreground, 125 a foreground service, 400 cached
            result.put("importance", exit.importance)
            sPreviousExit = result
        } catch (e: JSONException) {
            throw IllegalStateException(e)
        }
    }

    /**
     * For the run's first video start (see VideoStart#previousExit): how the process before this one ended, as Android kept it (Android
     * 11+), e.g. {"reason": "user_requested", "agoMs": 34000}, and its last state saved (see LastState), with how
     * long before now. A82ZMX0Z's process restarted three times, 13-34 s after the user left a video, and nothing said why: the exits
     * recordNew skips (the user's, the app's own, a cached kill) leave no failure. Null when nothing is known. On the main thread.
     */
    @JvmStatic
    fun describePreviousExit(context: Context): JSONObject? {
        // The run's first start usually ends before #recordNew runs, 10 s after the app starts (see SplashPresenter#runPerInstanceTasks):
        // it looks for the exit itself then, or it would have only the last state (a cold start by a link, 5.8 s, on 2026-12-06)
        if (VERSION.SDK_INT >= 30) {
            searchPreviousExit(context)
        }

        val lastState = LastState.findPrevious(context)
        val exit = sPreviousExit

        if (lastState == null && exit == null) {
            return null
        }

        val nowMs = System.currentTimeMillis()
        val result = JSONObject()

        try {
            if (exit != null) {
                result.put("reason", exit.optString("reason"))
                result.put("description", exit.opt("description"))
                result.put("agoMs", nowMs - exit.optLong("ts"))
                result.put("importance", exit.optInt("importance"))
            } else if (VERSION.SDK_INT < 30) {
                // Android 10 and before keep no exit: its last state (when, its age, what it did) is all there is
                result.put("reason", REASON_NOT_TOLD)
            }

            if (lastState != null) {
                val savedTs = lastState.optLong("ts", 0)
                lastState.remove("ts")
                lastState.remove("pid")

                if (savedTs > 0) {
                    lastState.put("savedAgoMs", nowMs - savedTs)
                }

                result.put("lastState", lastState)
            }
        } catch (e: JSONException) {
            throw IllegalStateException(e)
        }

        return result
    }

    /**
     * #findPreviousExit, unless it ran: one lookup of the system's exits for one pid, on the main thread once a process
     */
    @RequiresApi(30)
    private fun searchPreviousExit(context: Context) {
        val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager?

        if (activityManager == null) {
            return
        }

        try {
            findPreviousExit(context, activityManager)
        } catch (e: RuntimeException) {
            // The start is described without it
            android.util.Log.e("PlayerFailure", "Can't read the previous exit: $e")
        }
    }

    /**
     * The newest exit recorded, kept in its own file and written before recordNew returns. DebuggingData saved it on the main thread:
     * a process whose main thread hung (an ANR) never did, and the next one recorded the same exits again. Its value is the one until
     * this file has one.
     */
    private fun getLastSeenTs(context: Context): Long {
        val prefs = getPrefs(context)

        return if (prefs.contains(KEY_LAST_SEEN_TS)) prefs.getLong(KEY_LAST_SEEN_TS, 0) else DebuggingData.instance(context).getLastAppExitTs()
    }

    private fun setLastSeenTs(context: Context, ts: Long) {
        // On the disk now: the process may hang or die right after
        getPrefs(context).edit().putLong(KEY_LAST_SEEN_TS, ts).commit()
    }

    private fun getPrefs(context: Context): SharedPreferences {
        return context.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    }

    @VisibleForTesting
    @JvmStatic
    internal fun resetForTesting(context: Context) {
        getPrefs(context).edit().clear().commit()
    }

    /**
     * A WebView's sandboxed process that went with the app's main one: one exit, recorded for the main one. Alone, its renderer failed.
     */
    @RequiresApi(30)
    private fun isOfMainExit(context: Context, exit: ApplicationExitInfo, exits: List<ApplicationExitInfo>): Boolean {
        val process = exit.processName

        if (process == null || !process.contains(":sandboxed_process")) {
            return false
        }

        for (other in exits) {
            if (context.getPackageName() == other.processName && Math.abs(other.timestamp - exit.timestamp) <= SAME_EXIT_MS) {
                return true
            }
        }

        return false
    }

    /**
     * Android took it back while it was cached: killed by a signal, or by the low memory killer where it reports its kills
     */
    @RequiresApi(30)
    private fun isReclaimed(exit: ApplicationExitInfo): Boolean {
        return (exit.reason == ApplicationExitInfo.REASON_SIGNALED || exit.reason == ApplicationExitInfo.REASON_LOW_MEMORY) &&
            exit.importance >= RunningAppProcessInfo.IMPORTANCE_CACHED
    }

    /**
     * Android took it back for memory while it wasn't seen (perceptible or less, not cached) and did nothing: no player, no service, no
     * activity in front or in picture-in-picture, or nothing saved of what it did (see LastState). MZX5291X: 94 of its 95 app exits were
     * low_memory kills at importance 230 with no player, activity or service, about 4 a day, each written as a failure.
     */
    @RequiresApi(30)
    @VisibleForTesting
    @JvmStatic
    internal fun isIdleReclaimed(exit: ApplicationExitInfo, lastState: JSONObject?): Boolean {
        return isIdleReclaimed(exit.reason, exit.importance, lastState)
    }

    @RequiresApi(30)
    @VisibleForTesting
    @JvmStatic
    internal fun isIdleReclaimed(reason: Int, importance: Int, lastState: JSONObject?): Boolean {
        val isForMemory = reason == ApplicationExitInfo.REASON_SIGNALED || reason == ApplicationExitInfo.REASON_LOW_MEMORY

        if (!isForMemory || importance < RunningAppProcessInfo.IMPORTANCE_PERCEPTIBLE) {
            return false
        }

        if (lastState == null) {
            return true
        }

        val services = lastState.optJSONArray("services")
        val activity = lastState.optString("activity", "none")
        val isActivityShown = activity.endsWith(" resumed") || activity.endsWith(" paused") || lastState.optBoolean("pip")

        return !lastState.optBoolean("player") && (services == null || services.length() == 0) && !isActivityShown
    }

    /**
     * Of every reason (see ApplicationExitInfo#REASON_UNKNOWN), e.g. user_requested
     */
    @RequiresApi(30)
    private fun getAnyReasonName(reason: Int): String {
        val recorded = getReasonName(reason)

        if (recorded != null) {
            return recorded
        }

        return when (reason) {
            ApplicationExitInfo.REASON_EXIT_SELF -> "exit_self"
            ApplicationExitInfo.REASON_CRASH -> "crash"
            ApplicationExitInfo.REASON_PERMISSION_CHANGE -> "permission_change"
            ApplicationExitInfo.REASON_USER_REQUESTED -> "user_requested"
            ApplicationExitInfo.REASON_USER_STOPPED -> "user_stopped"
            ApplicationExitInfo.REASON_DEPENDENCY_DIED -> "dependency_died"
            ApplicationExitInfo.REASON_OTHER -> "other"
            14 -> "freezer" // ApplicationExitInfo.REASON_FREEZER, API 33
            15 -> "package_state_change" // ApplicationExitInfo.REASON_PACKAGE_STATE_CHANGE, API 34
            16 -> "package_updated" // ApplicationExitInfo.REASON_PACKAGE_UPDATED, API 34
            ApplicationExitInfo.REASON_UNKNOWN -> "unknown"
            else -> "reason_$reason"
        }
    }

    private fun getReasonName(reason: Int): String? {
        return when (reason) {
            ApplicationExitInfo.REASON_ANR -> "anr"
            ApplicationExitInfo.REASON_CRASH_NATIVE -> "crash_native"
            ApplicationExitInfo.REASON_LOW_MEMORY -> "low_memory"
            ApplicationExitInfo.REASON_EXCESSIVE_RESOURCE_USAGE -> "excessive_resource_usage"
            ApplicationExitInfo.REASON_INITIALIZATION_FAILURE -> "initialization_failure"
            ApplicationExitInfo.REASON_SIGNALED -> "signaled"
            else -> null
        }
    }

    /**
     * The main thread of the traces Android took, the thread holding the lock it waits for, if it does (e.g. a poToken being made,
     * which needs the main thread back: a deadlock), and hwui's RenderThread
     */
    @RequiresApi(30)
    private fun addTraces(failure: PlayerFailure, exit: ApplicationExitInfo) {
        val threads = readThreads(exit)
            ?: run {
                failure.detail("tracesMissing", "no trace stream")
                return
            }
        val main = findThread(threads, "\"main\"")
            ?: run {
                // Why nothing of the main thread is told: MZX5291X #105's ANR had none, and why wasn't known
                failure.detail("tracesMissing", if (threads.isEmpty()) "no threads" else "no main thread")
                return
            }

        failure.detail("mainThread", toJson(main))

        val holderTid = findLockHolderTid(main)
        val holder = if (holderTid != null) findThread(threads, " tid=$holderTid ") else null

        if (holder != null) {
            failure.detail("lockHolderThread", toJson(holder))
        }

        // hwui's: a main thread waiting on it in a draw (e.g. HardwareRenderer.setStopped, RenderProxy) waits for what it does, a GPU
        // or display call. AX3FKJJ1 #3's main thread waited there with no frame of the app's and no lock held, and its own stack wasn't
        // kept.
        val renderThread = findThread(threads, "\"RenderThread\"")

        if (renderThread != null) {
            failure.detail("renderThread", toJson(renderThread))
        }
    }

    /**
     * Each thread of the traces, its lines from its header (e.g. "main" prio=5 tid=1 Blocked) to the blank line after it. Empty when
     * there are none, null when Android kept no traces of the exit.
     */
    @RequiresApi(30)
    private fun readThreads(exit: ApplicationExitInfo): List<List<String>>? {
        val threads = ArrayList<List<String>>()

        try {
            val traces = exit.traceInputStream ?: return null

            BufferedReader(InputStreamReader(traces, StandardCharsets.UTF_8)).use { reader ->
                var thread: ArrayList<String>? = null
                var bytes = 0
                var line = reader.readLine()

                while (line != null && bytes < MAX_TRACE_BYTES) {
                    bytes += line.length + 1

                    if (line.startsWith("\"")) {
                        val newThread = ArrayList<String>()
                        threads.add(newThread)
                        thread = newThread
                    } else if (line.trim().isEmpty()) {
                        thread = null
                    }

                    thread?.add(line)
                    line = reader.readLine()
                }
            }
        } catch (e: IOException) {
            // What was read
        }

        return threads
    }

    /**
     * @param headerPart in the header line of the thread, e.g. "main" or " tid=37 "
     */
    @JvmStatic
    internal fun findThread(threads: List<List<String>>, headerPart: String): List<String>? {
        for (thread in threads) {
            val header = thread[0] + " "

            if (header.startsWith(headerPart) || (!headerPart.startsWith("\"") && header.contains(headerPart))) {
                return thread
            }
        }

        return null
    }

    /**
     * The tid of the thread that holds the lock the thread waits for, null when it doesn't wait for one
     */
    @JvmStatic
    internal fun findLockHolderTid(thread: List<String>): String? {
        for (line in thread) {
            val matcher = LOCK_HOLDER.matcher(line)

            if (matcher.find()) {
                return matcher.group(1)
            }
        }

        return null
    }

    /**
     * Scrubbed, its first and last lines when it's longer than MAX_TRACE_LINES, with how many were left out between them
     */
    @JvmStatic
    internal fun toJson(thread: List<String>): JSONArray {
        val result = JSONArray()
        val size = thread.size

        if (size <= MAX_TRACE_LINES) {
            for (line in thread) {
                result.put(Scrubber.scrub(line))
            }

            return result
        }

        val head = MAX_TRACE_LINES - TRACE_TAIL_LINES - 1

        for (i in 0 until head) {
            result.put(Scrubber.scrub(thread[i]))
        }

        result.put("  ... " + (size - head - TRACE_TAIL_LINES) + " lines left out")

        for (i in size - TRACE_TAIL_LINES until size) {
            result.put(Scrubber.scrub(thread[i]))
        }

        return result
    }
}
