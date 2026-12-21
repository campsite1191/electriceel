package com.campsite1191.cove.manager

import android.annotation.SuppressLint
import android.content.Context
import android.text.TextUtils
import android.util.Log
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaGroup
import com.campsite1191.cove.util.helpers.FileHelpers
import com.campsite1191.cove.util.helpers.Helpers
import com.campsite1191.cove.util.coroutines.Coroutines
import com.campsite1191.cove.R
import com.campsite1191.cove.model.Video
import com.campsite1191.cove.config.prefs.MainUIData
import com.campsite1191.cove.util.Utils
import com.campsite1191.cove.media.youtubeapi.service.YouTubeServiceManager
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapConcat
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.MutableSharedFlow
import java.io.File
import java.util.regex.Pattern
import kotlinx.coroutines.flow.flowOf

/**
 * Shows when the shorts were published, with the Dates on shorts card option (see MainUIData).<br/>
 * Their cards come without the date (see MediaItem.isDateMissing). It's looked up before the cards are shown (see HiddenVideoResolver):
 * with the user's own Data API key 50 videos a request, without one a player request per video.
 * It never changes, so it's kept on disk by the video id and looked up once.<br/>
 * The card shows it the way YouTube does on the other cards (e.g. "3 days ago"), so Hide old videos reads it too (see OldVideoFilter).
 */
class ShortsDateManager private constructor(context: Context) {
    private val mContext: Context = context
    private val mDatesFile: File
    private var mLookup: Lookup
    // Access order, so the least recently seen video is dropped first
    private val mDateById: MutableMap<String, Long> = object : LinkedHashMap<String, Long>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Long>?): Boolean {
            return size > MAX_DATES
        }
    }
    // The dates saved on disk are known
    private val mRestored = MutableSharedFlow<Boolean>(replay = 1)
    private val mSaveDates: Runnable = Runnable { Coroutines.runAsync(Runnable { saveDates() }) }

    fun interface Lookup {
        /**
         * @return video id -> publish time (ms), [NO_DATE] when the video has none. Failed videos are left out.
         */
        fun getDates(videoIds: List<String>?): Flow<Map<String, Long>>
    }

    init {
        mLookup = Lookup { videoIds ->
            YouTubeServiceManager.instance().getMediaItemService().getPublishedDatesObserve(videoIds)
        }
        mDatesFile = File(FileHelpers.getFilesDir(context), DATES_FILE)
        Coroutines.runAsync(Runnable { restoreDates() })
    }

    /**
     * Not kept: the option is the account's (see MainUIData)
     */
    private fun isEnabled(): Boolean {
        return MainUIData.instance(mContext).isShortsDateEnabled()
    }

    /**
     * Holds until the dates of the shorts that come without are known (see HiddenVideoResolver).
     * A failed lookup doesn't hold the cards back: they're shown without, and it's tried again with the next ones.
     */
    fun resolve(mediaGroups: List<MediaGroup?>?): Flow<Boolean> {
        if (mediaGroups == null || !isEnabled()) {
            return flowOf(true)
        }

        return mRestored.take(1).flatMapConcat {
            val videoIds = getUnknownVideoIds(mediaGroups)

            if (videoIds.isEmpty()) {
                flowOf(true)
            } else {
                mLookup.getDates(videoIds)
                    .map { dates ->
                        onResolved(dates)
                        true
                    }
                    // Show the cards rather than nothing
                    .catch { error ->
                        Log.e(TAG, String.format("Can't find the dates: %s", error.message))
                        emit(true)
                    }
            }
        }
    }

    /**
     * The shorts without the date that weren't looked up yet
     */
    private fun getUnknownVideoIds(mediaGroups: List<MediaGroup?>): List<String> {
        val result: MutableSet<String> = LinkedHashSet()

        synchronized(mDateById) {
            for (mediaGroup in mediaGroups) {
                val items = mediaGroup?.mediaItems

                if (items == null) {
                    continue
                }

                for (item in items) {
                    val videoId = if (item != null && item.isDateMissing) item.videoId else null

                    if (videoId != null && !mDateById.containsKey(videoId)) {
                        result.add(videoId)
                    }
                }
            }
        }

        return ArrayList(result)
    }

    private fun onResolved(dates: Map<String, Long>?) {
        if (dates == null || dates.isEmpty()) {
            return
        }

        synchronized(mDateById) {
            mDateById.putAll(dates)
        }

        Utils.postDelayed(mSaveDates, SAVE_DELAY_MS)
    }

    /**
     * Puts the date in the second title of a short that comes without it, once it's known (see VideoGroup)
     */
    fun addDate(video: Video?) {
        if (video == null || video.isDateAdded) {
            return
        }

        val mediaItem = video.mediaItem ?: return

        if (!mediaItem.isDateMissing || !isEnabled()) {
            return
        }

        val publishedMs = getCached(video.videoId) ?: return

        if (publishedMs == NO_DATE) {
            return
        }

        video.secondTitle = addDate(video.secondTitle, getDateText(mContext, publishedMs, System.currentTimeMillis()))
        video.isDateAdded = true
    }

    private fun getCached(videoId: String?): Long? {
        if (videoId == null) {
            return null
        }

        synchronized(mDateById) {
            return mDateById[videoId]
        }
    }

    /**
     * Looks up with the given one from now on and forgets the dates
     */
    fun resetForTesting(lookup: Lookup) {
        mLookup = lookup

        synchronized(mDateById) {
            mDateById.clear()
        }

        mRestored.tryEmit(true)
    }

    fun getDatesFileForTesting(): File = mDatesFile

    fun saveDatesForTesting() {
        saveDates()
    }

    fun restoreDatesForTesting() {
        synchronized(mDateById) {
            mDateById.clear()
        }

        restoreDates()
    }

    private fun restoreDates() {
        val restored: MutableMap<String, Long> = LinkedHashMap()

        try {
            val content = FileHelpers.getFileContents(mDatesFile)

            for (line in content?.split("\n") ?: emptyList()) {
                // Video id, publish time (ms)
                val fields = line.split("\t")
                val publishedMs = if (fields.size == 2) Helpers.parseLong(fields[1], NO_DATE) else NO_DATE

                if (fields[0].isNotEmpty() && publishedMs != NO_DATE) {
                    restored[fields[0]] = publishedMs
                }
            }
        } catch (e: RuntimeException) {
            Log.e(TAG, String.format("Can't read %s: %s", mDatesFile, e.message))
        }

        // Always emitted, on the main thread like the lookups: the cards wait for it
        Utils.post(Runnable {
            synchronized(mDateById) {
                for (entry in restored.entries) {
                    // Found this session meanwhile: the same date
                    if (!mDateById.containsKey(entry.key)) {
                        mDateById[entry.key] = entry.value
                    }
                }
            }

            mRestored.tryEmit(true)
        })
    }

    private fun saveDates() {
        val content = StringBuilder()

        synchronized(mDateById) {
            for (entry in mDateById.entries) {
                val publishedMs: Long? = entry.value

                // Without a date the video is looked up again next session
                if (publishedMs == null || publishedMs == NO_DATE || entry.key.contains("\t") || entry.key.contains("\n")) {
                    continue
                }

                content.append(entry.key).append('\t').append(publishedMs).append('\n')
            }
        }

        val parent = mDatesFile.parentFile

        if (parent != null && (parent.exists() || parent.mkdirs())) {
            FileHelpers.stringToFile(content.toString(), mDatesFile)
        }
    }

    companion object {
        private const val TAG = "ShortsDateManager"
        private const val DATES_FILE = "shortsdate/dates.tsv"
        private const val NO_DATE = 0L // the video has none (e.g. private), not looked up again this session
        private const val MAX_DATES = 5_000
        private const val SAVE_DELAY_MS = 10_000L
        private val DELIM = " " + Video.TERTIARY_TEXT_DELIM + " "
        // The marks that wrap mixed RTL and LTR text (see ServiceHelper.createInfo)
        private val BIDI_MARKS = Pattern.compile("[\\u200E\\u200F\\u202A-\\u202E\\u2066-\\u2069]")
        private const val MINUTE_MS = 60 * 1_000L
        private const val HOUR_MS = 60 * MINUTE_MS
        private const val DAY_MS = 24 * HOUR_MS
        // The same as OldVideoFilter's
        private const val DAYS_IN_WEEK = 7
        private const val DAYS_IN_MONTH = 30
        private const val DAYS_IN_YEAR = 365
        @SuppressLint("StaticFieldLeak")
        private var sInstance: ShortsDateManager? = null

        @JvmStatic
        fun instance(context: Context?): ShortsDateManager {
            var instance = sInstance

            if (instance == null) {
                instance = ShortsDateManager(context!!.applicationContext)
                sInstance = instance
            }

            return instance
        }

        /**
         * The date goes after the channel or the views, before the handle that ends the line (e.g. "Channel • 3 days ago • @handle"),
         * so a narrow card still shows it
         */
        @JvmStatic
        fun addDate(secondTitle: CharSequence?, date: CharSequence): CharSequence {
            val title = secondTitle ?: return date

            if (TextUtils.isEmpty(title)) {
                return date
            }

            val text = title.toString()
            val index = text.lastIndexOf(DELIM)
            val lastStart = if (index != -1) index + DELIM.length else 0

            if (!isHandle(text.substring(lastStart))) {
                return TextUtils.concat(title, DELIM, date)
            }

            if (index == -1) {
                return TextUtils.concat(date, DELIM, title)
            }

            return TextUtils.concat(title.subSequence(0, index), DELIM, date, title.subSequence(index, title.length))
        }

        /**
         * The age as YouTube shows it on the other cards (e.g. "3 days ago"): rounded down, a month is 30 days
         */
        @JvmStatic
        fun getDateText(context: Context, publishedMs: Long, nowMs: Long): String {
            val ageMs = Math.max(0L, nowMs - publishedMs)
            val days = ageMs / DAY_MS

            if (days >= DAYS_IN_YEAR) {
                return getQuantityText(context, R.plurals.years_ago, days / DAYS_IN_YEAR)
            }

            if (days >= DAYS_IN_MONTH) {
                return getQuantityText(context, R.plurals.months_ago, days / DAYS_IN_MONTH)
            }

            if (days >= DAYS_IN_WEEK) {
                return getQuantityText(context, R.plurals.weeks_ago, days / DAYS_IN_WEEK)
            }

            if (days > 0) {
                return getQuantityText(context, R.plurals.days_ago, days)
            }

            if (ageMs >= HOUR_MS) {
                return getQuantityText(context, R.plurals.hours_ago, ageMs / HOUR_MS)
            }

            if (ageMs >= MINUTE_MS) {
                return getQuantityText(context, R.plurals.minutes_ago, ageMs / MINUTE_MS)
            }

            return getQuantityText(context, R.plurals.seconds_ago, ageMs / 1_000)
        }

        private fun isHandle(text: String): Boolean {
            return BIDI_MARKS.matcher(text).replaceAll("").trim().startsWith("@")
        }

        private fun getQuantityText(context: Context, resId: Int, count: Long): String {
            return context.resources.getQuantityString(resId, count.toInt(), count.toString())
        }
    }
}
