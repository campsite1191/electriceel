package com.campsite1191.cove.smartyoutubetv2.common.diagnostics

import androidx.annotation.VisibleForTesting

import androidx.media3.exoplayer.upstream.Allocator
import androidx.media3.exoplayer.upstream.DefaultAllocator

import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

import java.lang.ref.WeakReference
import java.util.ArrayList
import java.util.HashMap

/**
 * What the app's heap holds, as far as the app can count it, for a failure's and a start's state (see DeviceCapabilities#buildState):
 * the players' buffers, the players and the threads alive, and the rows of videos its screens keep.<br/>
 * A heap that fills said how full it was and nothing of what with: KZT4NKF7 #43-#44 had 277 then 374 of 384 MB four minutes apart
 * with nothing buffered, on videos of 2 Mbit/s whose whole buffer is 25 MB (SmartTube #6630 grows the same 24 MB a minute). The buffers
 * are the one big thing known to be there: with them counted, a heap they don't explain is something else's, and the players, threads
 * and rows are what could be left behind.<br/>
 * Told on the main thread (a player made or released), read on the thread that writes a failure.
 */
object HeapContents {
    /**
     * The thread names with the most threads, told with a state (see #buildThreads)
     */
    internal const val MAX_THREAD_GROUPS = 8

    /**
     * A thread's name is told up to this length
     */
    internal const val MAX_THREAD_NAME_LENGTH = 40

    /**
     * A heap that holds this much is told with a start that played too (see #isHigh): about what the buffer of a 4K video and the
     * rest of the app come to, 137 MB at the 95th percentile of the failures of December 2026
     */
    private const val HIGH_BYTES = 150 * 1024 * 1024L
    private const val MEGABYTE = 1024 * 1024

    /**
     * Of a thread with no name
     */
    private const val UNNAMED = "unnamed"
    private val sPlayers = ArrayList<PlayerRef>()
    private var sMade = 0
    private var sReleased = 0
    @Volatile
    private var sRows: Rows? = null
    @VisibleForTesting
    @JvmField
    internal var sThreads: Threads = Threads { getThreadNames() }
    @VisibleForTesting
    @JvmField
    internal var sMemory: Memory = Memory { getMemory() }

    /**
     * The rows of videos the app's screens keep (a section's, the player's suggestions, a search's)
     */
    interface Rows {
        /**
         * @return the rows alive, and the videos in them
         */
        fun count(): IntArray
    }

    @VisibleForTesting
    internal fun interface Threads {
        fun getNames(): List<String>
    }

    @VisibleForTesting
    internal fun interface Memory {
        /**
         * @return the heap's bytes in use, and the most it may grow to
         */
        fun get(): LongArray
    }

    /**
     * A player made, weakly: one the collector took isn't alive
     */
    private class PlayerRef(player: Any, allocator: Allocator) {
        val player = WeakReference(player)
        val allocator = WeakReference(allocator)
        var isReleased = false

        /**
         * The player, or its buffer: a load that goes on after its release keeps the buffer
         */
        fun isAlive(): Boolean {
            return player.get() != null || allocator.get() != null
        }
    }

    /**
     * @param allocator of the player's buffer (see LoadControl#getAllocator)
     */
    @JvmStatic
    @Synchronized
    fun onPlayerMade(player: Any, allocator: Allocator) {
        prune()
        sMade++
        sPlayers.add(PlayerRef(player, allocator))
    }

    /**
     * The player was released: its buffer is let go of (see DefaultLoadControl#onReleased)
     */
    @JvmStatic
    @Synchronized
    fun onPlayerReleased(player: Any) {
        for (ref in sPlayers) {
            if (ref.player.get() === player && !ref.isReleased) {
                ref.isReleased = true
                sReleased++
                return
            }
        }
    }

    /**
     * @param rows null for none
     */
    @JvmStatic
    fun setRows(rows: Rows?) {
        sRows = rows
    }

    /**
     * Whether the heap holds a lot (see HIGH_BYTES), or half of what it may grow to when that's less: its contents are worth telling
     * with a start that played (see VideoStarts#build), which has no state otherwise
     */
    @JvmStatic
    fun isHigh(): Boolean {
        val memory = sMemory.get()

        return memory[0] >= Math.min(HIGH_BYTES, memory[1] / 2)
    }

    /**
     * bufferMb, what the players' buffers hold of media (see Allocator#getTotalBytesAllocated), and pooledMb, what they keep to hold
     * the next (see DefaultAllocator#getUnusedBytesAllocated): both are the heap's. players: made since the process started, open (made
     * and not released), and alive (not collected yet, released or not: a released one stays till the collector comes, one that
     * stays for good is kept by something). threads, and threadGroups, the names with the most of them (see #buildThreads). rows and
     * rowVideos: the rows of videos the screens keep and the videos in them, left out before the first row is made.
     */
    @JvmStatic
    @Throws(JSONException::class)
    fun build(): JSONObject {
        val result = JSONObject()
        var allocatedBytes = 0L
        var pooledBytes = 0L
        var alive = 0
        var made = 0
        var open = 0

        synchronized(this) {
            prune()
            made = sMade
            open = sMade - sReleased

            for (ref in sPlayers) {
                alive++
                val allocator = ref.allocator.get()

                if (allocator != null) {
                    allocatedBytes += allocator.totalBytesAllocated
                    pooledBytes += if (allocator is DefaultAllocator) allocator.unusedBytesAllocated else 0
                }
            }
        }

        result.put("bufferMb", allocatedBytes / MEGABYTE)
        result.put("pooledMb", pooledBytes / MEGABYTE)

        val players = JSONObject()
        players.put("made", made)
        players.put("open", open)
        players.put("alive", alive)
        result.put("players", players)

        buildThreads(result)

        val rows = sRows
        val counts = rows?.count()

        if (counts != null && counts.size == 2) {
            result.put("rows", counts[0])
            result.put("rowVideos", counts[1])
        }

        return result
    }

    /**
     * threads, how many the process has, and threadGroups, the MAX_THREAD_GROUPS names with the most as {name, count}, most first: a
     * name is told up to its first space with its numbers as # (see #groupName), so the threads of a pool are one group. Threads left
     * behind (a player's, a load's, a connection's) are many of one name. Only the names told are scrubbed as an error's text is (see
     * Scrubber): a few, where the process has hundreds of threads and this runs on the main thread.
     */
    @Throws(JSONException::class)
    private fun buildThreads(result: JSONObject) {
        val names = sThreads.getNames()
        val counts = HashMap<String, Int>()

        for (name in names) {
            val group = groupName(name)
            val count = counts[group]
            counts[group] = if (count != null) count + 1 else 1
        }

        val groups = ArrayList(counts.entries)
        // The most first, the ones of as many by name: the same threads give the same list
        groups.sortWith(Comparator { a, b ->
            if (a.value != b.value) b.value - a.value else a.key.compareTo(b.key)
        })

        val threadGroups = JSONArray()

        for (i in 0 until minOf(groups.size, MAX_THREAD_GROUPS)) {
            val name = Scrubber.scrub(groups[i].key)
            val group = JSONObject()
            group.put("name", if (name != null && name.isNotEmpty()) name else UNNAMED)
            group.put("count", groups[i].value)
            threadGroups.put(group)
        }

        result.put("threads", names.size)
        result.put("threadGroups", threadGroups)
    }

    /**
     * A thread's name without what tells its threads apart, or where it connects to: up to its first space ("OkHttp
     * https://host/..." and "OkHttp ConnectionPool" are OkHttp's), its numbers as # ("pool-3-thread-1" is "pool-#-thread-#"), cut to
     * MAX_THREAD_NAME_LENGTH. Read a character at a time: once for each of the process's threads.
     */
    @VisibleForTesting
    @JvmStatic
    internal fun groupName(name: String?): String {
        val trimmed = name?.trim() ?: ""
        val result = StringBuilder()
        var isInNumber = false
        var i = 0

        while (i < trimmed.length && result.length < MAX_THREAD_NAME_LENGTH) {
            val c = trimmed[i]

            if (c == ' ') {
                break
            }

            val isDigit = c in '0'..'9'

            if (!isDigit) {
                result.append(c)
            } else if (!isInNumber) {
                result.append('#')
            }

            isInNumber = isDigit
            i++
        }

        return if (result.length > 0) result.toString() else UNNAMED
    }

    /**
     * Of every thread of the process, from its topmost group down
     */
    private fun getThreadNames(): List<String> {
        var group = Thread.currentThread().threadGroup

        while (group != null && group.parent != null) {
            group = group.parent
        }

        val result = ArrayList<String>()

        if (group == null) {
            return result
        }

        var threads = arrayOfNulls<Thread>(group.activeCount() + 16)
        var count = group.enumerate(threads, true)

        // Some started meanwhile: they filled the array, and the rest was left out
        while (count >= threads.size) {
            threads = arrayOfNulls<Thread>(threads.size * 2)
            count = group.enumerate(threads, true)
        }

        for (i in 0 until count) {
            result.add(threads[i]!!.name)
        }

        return result
    }

    private fun getMemory(): LongArray {
        val runtime = Runtime.getRuntime()

        return longArrayOf(runtime.totalMemory() - runtime.freeMemory(), runtime.maxMemory())
    }

    /**
     * The players the collector took are gone, released or not
     */
    private fun prune() {
        val iterator: MutableIterator<PlayerRef> = sPlayers.iterator()

        while (iterator.hasNext()) {
            if (!iterator.next().isAlive()) {
                iterator.remove()
            }
        }
    }

    @VisibleForTesting
    @JvmStatic
    @Synchronized
    internal fun resetForTesting() {
        sPlayers.clear()
        sMade = 0
        sReleased = 0
        sRows = null
        sThreads = Threads { getThreadNames() }
        sMemory = Memory { getMemory() }
    }
}
