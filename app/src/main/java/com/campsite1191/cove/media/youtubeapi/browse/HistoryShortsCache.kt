package com.campsite1191.cove.media.youtubeapi.browse

import android.util.Log
import com.campsite1191.cove.di.GlobalPreferencesEntryPoint
import com.campsite1191.cove.media.googlecommon.common.converters.json.APP_JSON
import com.campsite1191.cove.media.youtubeapi.app.nsigsolver.common.CacheService
import com.campsite1191.cove.media.youtubeapi.app.nsigsolver.common.CachedData
import com.campsite1191.cove.media.youtubeapi.common.models.gen.ItemWrapper
import com.campsite1191.cove.media.youtubeapi.common.models.gen.feedbackTokenProp
import com.campsite1191.cove.media.youtubeapi.common.models.gen.feedbackToken2
import com.campsite1191.cove.media.youtubeapi.common.models.gen.videoIdProp
import com.campsite1191.cove.media.youtubeapi.service.YouTubeSignInService
import com.campsite1191.cove.util.prefs.GlobalPreferences
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import java.util.concurrent.locks.ReentrantLock
import kotlin.concurrent.withLock

/**
 * The shorts of History, its row of Shorts History (see BrowseService.getHistoryRows), kept between the runs for the selected
 * account, so History doesn't read its pages for them each time it's shown. The first page of History, read each time, tells what
 * changed since: the shorts watched since go on top, a short watched again moving up. When more than a page was watched since, or
 * the page after the kept shorts can't be read anymore (e.g. its key expired), they're looked for again.<br/>
 * A short removed from History here leaves them, and all of them go when History is cleared here. One removed elsewhere stays till
 * they're looked for again.<br/>
 * Read and written off the main thread (e.g. the load of History, the next pages of its row of shorts, a removal), one at a time.
 */
internal object HistoryShortsCache {
    private val TAG = HistoryShortsCache::class.java.simpleName
    private const val SECTION = "history-shorts"
    private const val KEY = "shorts"

    // More than that: they're looked for again rather than kept growing with each short watched
    const val MAX_SHORTS = 200

    /**
     * @param shorts newest first
     * @param nextKey the page of History after the ones the shorts were read from
     * @param pageIds the videos of the first page of History when the shorts were last checked, in its order
     */
    data class Entry(val shorts: List<ItemWrapper?>, val nextKey: String?, val pageIds: List<String>)

    // As kept on disk: a field can come back null
    @Serializable
    private data class Stored(
        val shorts: List<ItemWrapper?>? = null,
        val nextKey: String? = null,
        val pageIds: List<String?>? = null
    )

    // One for all the functions, the static ones of Java's calls too
    private val lock = ReentrantLock()
    private var entry: Entry? = null

    // The account of the entry. Null: none read yet.
    private var profile: String? = null

    /**
     * The shorts kept for the selected account, null when there are none (e.g. signed out, the first load)
     */
    fun get(): Entry? {
        return (lock).withLock {
            val current = profileValue ?: return null

            if (profile != current) {
                entry = load(current)
                profile = current
            }

            entry
        }
    }

    fun put(newEntry: Entry) {
        (lock).withLock {
            val current = profileValue ?: return

            entry = newEntry
            profile = current
            store(current, newEntry)
        }
    }

    /**
     * The page after the kept shorts was read (see BrowseService.continueGroupTV): its shorts are added, when it's the one after them
     *
     * @param fromKey the key the page was read with
     */
    fun append(fromKey: String?, shorts: List<ItemWrapper?>, nextKey: String?) {
        (lock).withLock {
            val current = get() ?: return

            if (fromKey == null || fromKey != current.nextKey || current.shorts.size >= MAX_SHORTS) {
                return
            }

            put(current.copy(shorts = current.shorts + shorts, nextKey = nextKey))
        }
    }

    /**
     * The ids of the kept shorts, when the page read with the key is the one after them, null when it isn't (e.g. they were looked for
     * again since). A page read with a key kept from an earlier run can start with some of them again, e.g. when the key counts the
     * videos from the top of History, which has grown since.
     */
    fun getKeptIds(fromKey: String?): Set<String>? {
        (lock).withLock {
            val current = get() ?: return null

            if (fromKey == null || fromKey != current.nextKey) {
                return null
            }

            return current.shorts.mapNotNull { it?.videoIdProp }.toSet()
        }
    }

    /**
     * The page after the kept shorts can't be read (e.g. its key expired): they're looked for again on the next load
     */
    fun onNextPageFailed(fromKey: String?) {
        (lock).withLock {
            if (fromKey != null && fromKey == get()?.nextKey) {
                clear()
            }
        }
    }

    /**
     * The short removed from History (see YouTubeMediaItemService.markAsNotInterested)
     */
    fun remove(feedbackToken: String?) {
        (lock).withLock {
            val current = get() ?: return

            if (feedbackToken == null) {
                return
            }

            val left = current.shorts.filter { it == null || (it.feedbackTokenProp != feedbackToken && it.feedbackToken2 != feedbackToken) }

            if (left.size != current.shorts.size) {
                put(current.copy(shorts = left))
            }
        }
    }

    /**
     * History is cleared, or the shorts are to be looked for again
     */
    fun clear() {
        (lock).withLock {
            val current = profileValue ?: return

            entry = null
            profile = current

            try {
                CacheService.clear(SECTION)
            } catch (e: Exception) {
                Log.e(TAG, String.format("Can't clear the shorts of History: %s", e.message))
            }
        }
    }

    private val profileValue: String? get() {
        if (!GlobalPreferencesEntryPoint.isInitialized()) {
            return null
        }

        return YouTubeSignInService.instance.selectedAccountValue?.profileName
    }

    private fun load(profile: String): Entry? {
        return try {
            val cached = CacheService.load(SECTION, KEY) ?: return null

            // Another account's
            if (cached.version != profile) {
                return null
            }

            val stored = APP_JSON.decodeFromString<Stored>(cached.code)

            Entry(stored.shorts ?: return null, stored.nextKey, stored.pageIds?.filterNotNull() ?: return null)
        } catch (e: Exception) {
            Log.e(TAG, String.format("Can't load the shorts of History: %s", e.message))
            null
        }
    }

    private fun store(profile: String, entry: Entry) {
        try {
            CacheService.store(SECTION, KEY, CachedData(APP_JSON.encodeToString(Stored(entry.shorts, entry.nextKey, entry.pageIds)), profile))
        } catch (e: Exception) {
            Log.e(TAG, String.format("Can't store the shorts of History: %s", e.message))
        }
    }
}
