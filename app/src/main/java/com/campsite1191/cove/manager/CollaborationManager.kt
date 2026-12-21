package com.campsite1191.cove.manager

import android.annotation.SuppressLint
import android.content.Context
import android.util.Log
import com.campsite1191.cove.util.helpers.FileHelpers
import com.campsite1191.cove.util.coroutines.Coroutines
import com.campsite1191.cove.util.coroutines.Coroutines.cacheIn
import com.campsite1191.cove.config.prefs.CollaborationsData
import com.campsite1191.cove.util.Utils
import com.campsite1191.cove.media.youtubeapi.service.YouTubeServiceManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.asFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapMerge
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.onCompletion
import java.io.File
import java.util.Collections
import java.util.LinkedHashMap
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map

/**
 * Tells a collaboration by the channel name on its card. TV shows one as a plain "X and Y", without the channels,
 * so it's taken as one when X and Y are both channel names but "X and Y" itself isn't (e.g. "Dan and Phil").<br></br>
 * A name is a channel name when a channel search finds a channel called exactly that. Each name is searched once,
 * signed out (it stays out of the search history), before the cards are shown, and the answer is cached on disk.<br></br>
 * A "not a channel" is searched again once it's a few days old, in the background (see [.RECHECK_MS]): a channel
 * days old isn't found by its name yet (e.g. "Will Tenny", made 4 days before its first collaboration), weeks later it is.<br></br>
 * Only the English "and" is known: in another app language no collaboration is found.
 */
class CollaborationManager private constructor(private val mContext: Context) {
    private val mNamesFile: File = File(FileHelpers.getFilesDir(mContext), NAMES_FILE)
    private var mChannelSearch: ChannelSearch = ChannelSearch { query ->
        YouTubeServiceManager.instance().getContentService().getChannelNamesObserve(query)
    }
    private var mClock: Clock = Clock { System.currentTimeMillis() }
    // Name key -> what the search told. Access order, so the names unused the longest are dropped first.
    private val mAnswers: MutableMap<String, Answer> = Collections.synchronizedMap(
        object : LinkedHashMap<String, Answer>(16, 0.75f, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Answer>): Boolean {
                return size > CollaborationManager.MAX_NAMES
            }
        })
    // The search failed, don't repeat it this session
    private val mFailedNames: MutableSet<String> = Collections.newSetFromMap(ConcurrentHashMap<String, Boolean>())
    private val mRunningSearches = ConcurrentHashMap<String, Flow<Boolean>>()
    private val mScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    // Key -> the name, of the answers waiting to be searched again (see #recheck). Guards mIsRechecking too.
    private val mRecheckNames = LinkedHashMap<String, String>()
    private var mIsRechecking = false
    private val mSaveNames: Runnable = Runnable { Coroutines.runAsync(Runnable { saveNames() }) }

    init {
        Coroutines.runAsync(Runnable { restoreNames() })
    }

    fun interface Clock {
        fun now(): Long
    }

    /**
     * What a channel search told about a name, and when
     */
    class Answer(@JvmField val isChannel: Boolean, @JvmField val checkedMs: Long) {
        /**
         * A "not a channel" to search again. A channel stays one. The time is in the future when the clock was wrong then or now:
         * searched again too, rather than kept until then.
         */
        fun isStale(nowMs: Long): Boolean {
            return !isChannel && (nowMs - checkedMs >= CollaborationManager.RECHECK_MS || nowMs < checkedMs)
        }
    }

    fun interface ChannelSearch {
        /**
         * @return the names of the channels found, an error when the search failed
         */
        fun getChannelNames(query: String?): Flow<List<String>>
    }

    fun interface NameCheck {
        /**
         * @return null while it isn't known
         */
        fun isChannelName(name: String): Boolean?
    }

    /**
     * What the names known so far tell about a card
     */
    class Verdict private constructor(
        @JvmField val isCollaboration: Boolean?, // null while undecided
        @JvmField val neededName: String? // the name to look up next while undecided
    ) {
        companion object {
            @JvmField
            val NO: Verdict = Verdict(false, null)

            @JvmField
            val YES: Verdict = Verdict(true, null)

            @JvmStatic
            fun need(name: String): Verdict {
                return Verdict(null, name)
            }
        }
    }

    /**
     * Collaborations are looked for in the section (MediaGroup.TYPE_*)
     */
    fun isEnabled(sectionId: Int): Boolean {
        return getData().isEnabled(sectionId)
    }

    fun isHidden(sectionId: Int): Boolean {
        return getData().isHidingEnabled(sectionId)
    }

    fun isMarked(sectionId: Int): Boolean {
        return getData().isMarkingEnabled(sectionId)
    }

    /**
     * Not kept, like in OldVideoFilter: after CollaborationsData.resetInstanceForTesting a kept one would be stale
     */
    private fun getData(): CollaborationsData {
        return CollaborationsData.instance(mContext)
    }

    /**
     * @return null while a name it needs hasn't been looked up
     */
    fun getCachedResult(author: String?): Boolean? {
        return judge(author, NameCheck { getKnown(it) }).isCollaboration
    }

    /**
     * Looks up the names the cards need, a few at a time, before they're shown (see HiddenVideoResolver).
     * Every name a card might need is searched at once, its whole name and each side of each "and", rather than one after
     * the other: a search takes about 0.4 s on a Shield. A name the answer doesn't need costs a search, kept like the others
     * (e.g. the sides of "Dan and Phil", one channel).<br></br>
     * The stale answers a card's verdict read are searched again in the background, the card is shown with them (see [.recheck]).<br></br>
     * Completes once every card is answered or its search failed.
     */
    fun resolve(authors: Collection<String>): Flow<Boolean> {
        val names = LinkedHashMap<String, String>() // key -> the name searched
        val staleNames = LinkedHashMap<String, String>() // key -> the name searched again
        val nowMs = mClock.now()

        for (author in authors) {
            if (!needsSearch(judge(author, NameCheck { getKnown(it, nowMs, staleNames) }))) {
                continue
            }

            for (name in getSearchNames(author)) {
                val key = getKey(name)!!

                if (getKnown(name) == null && !mFailedNames.contains(key)) {
                    names.putIfAbsent(key, name)
                }
            }
        }

        val lookups: Flow<Boolean> = if (names.isEmpty()) flowOf(true) else flow {
            names.values.asFlow()
                .flatMapMerge(MAX_PARALLEL_SEARCHES) { name -> search(name) }
                .collect { }

            emit(true)
        }

        // After the searches the cards wait for
        return lookups.onCompletion { recheck(staleNames) }
    }

    /**
     * Searches the names again in the background, one at a time across the loads, after the searches of the cards shown:
     * the rows being filled need the pool more (see Coroutines). The cards keep the answers they had, the next load gets the new ones.
     */
    private fun recheck(names: Map<String, String>) {
        if (names.isEmpty()) {
            return
        }

        synchronized(mRecheckNames) {
            for ((key, value) in names.entries) {
                mRecheckNames.putIfAbsent(key, value)
            }

            if (mIsRechecking) {
                return
            }

            mIsRechecking = true
        }

        recheckNext()
    }

    private fun recheckNext() {
        var name: String? = null

        synchronized(mRecheckNames) {
            val iterator = mRecheckNames.entries.iterator()

            while (name == null && iterator.hasNext()) {
                val entry = iterator.next()
                iterator.remove()
                val answer = mAnswers[entry.key]

                // Searched since it was queued, dropped, or its search failed this session
                if (answer != null && answer.isStale(mClock.now()) && !mFailedNames.contains(entry.key)) {
                    name = entry.value
                }
            }

            if (name == null) {
                mIsRechecking = false
                return
            }
        }

        // The search returns its error as a result: the queue goes on either way
        Coroutines.execute(search(name!!), null, { recheckNext() }, Runnable { recheckNext() })
    }

    /**
     * The names the answer for the card might need (see [.judge]): the whole name, then each side of each "and"
     */
    private fun getSearchNames(author: String): List<String> {
        val names = ArrayList<String>()
        names.add(author.trim())
        names.addAll(getChannelNames(author))
        return names
    }

    private fun needsSearch(verdict: Verdict): Boolean {
        return verdict.isCollaboration == null && !mFailedNames.contains(getKey(verdict.neededName)!!)
    }

    /**
     * One search per name at a time, shared by the cards that need it. A failed one isn't repeated this session.
     */
    private fun search(name: String): Flow<Boolean> {
        val key = getKey(name)!!

        return mRunningSearches.computeIfAbsent(key) {
            mChannelSearch.getChannelNames(name)
                .map { names ->
                    mAnswers[key] = Answer(containsName(names, name), mClock.now())
                    Utils.postDelayed(mSaveNames, SAVE_DELAY_MS)
                    true
                }
                .catch { error ->
                    Log.e(TAG, String.format("Can't search for the channel %s: %s", name, error.message))
                    mFailedNames.add(key) // a stale answer keeps its old one
                    emit(true)
                }
                .onCompletion { mRunningSearches.remove(key) }
                .cacheIn(mScope)
        }
    }

    private fun getKnown(name: String): Boolean? {
        val answer = mAnswers[getKey(name)!!]
        return answer?.isChannel
    }

    /**
     * As [.getKnown], collects the stale answer to search again
     */
    private fun getKnown(name: String, nowMs: Long, staleNames: MutableMap<String, String>): Boolean? {
        val key = getKey(name)!!
        val answer = mAnswers[key]

        if (answer != null && answer.isStale(nowMs) && !mFailedNames.contains(key)) {
            staleNames.putIfAbsent(key, name)
        }

        return answer?.isChannel
    }

    /**
     * Searches with the given one from now on and forgets every name
     */
    fun resetForTesting(search: ChannelSearch) {
        resetForTesting(search, Clock { System.currentTimeMillis() })
    }

    /**
     * As [.resetForTesting], the answers are timed by the given clock
     */
    fun resetForTesting(search: ChannelSearch, clock: Clock) {
        mChannelSearch = search
        mClock = clock
        mAnswers.clear()
        mFailedNames.clear()
        mRunningSearches.clear()

        synchronized(mRecheckNames) {
            mRecheckNames.clear()
            mIsRechecking = false
        }
    }

    private fun restoreNames() {
        val content = FileHelpers.getFileContents(mNamesFile)

        if (content != null) {
            readNames(content, mAnswers)
        }
    }

    private fun saveNames() {
        val content = synchronized(mAnswers) { writeNames(mAnswers) }
        val parent = mNamesFile.parentFile

        if (parent != null && (parent.exists() || parent.mkdirs())) {
            FileHelpers.stringToFile(content, mNamesFile)
        }
    }

    companion object {
        private val TAG: String = CollaborationManager::class.java.simpleName
        private const val SEPARATOR = " and "
        private const val NAMES_FILE = "collaborations/channel_names.tsv"
        private const val CHANNEL = "1"
        private const val NOT_CHANNEL = "0"
        private const val MAX_NAMES = 5_000
        private const val SAVE_DELAY_MS = 10_000L
        private const val MAX_PARALLEL_SEARCHES = 4

        /**
         * A "not a channel" older than that is searched again. A collaboration is in the feeds for a week or two:
         * a channel missed at its first card still gets its mark on the later ones.
         */
        const val RECHECK_MS = 3 * 24 * 60 * 60 * 1_000L

        @SuppressLint("StaticFieldLeak")
        private var sInstance: CollaborationManager? = null

        @JvmStatic
        fun instance(context: Context?): CollaborationManager {
            if (sInstance == null) {
                sInstance = CollaborationManager(context!!.applicationContext)
            }

            return sInstance!!
        }

        /**
         * The channel name on the card might be a collaboration's. Others are never looked up.
         */
        @JvmStatic
        fun isCandidate(author: String?): Boolean {
            return author != null && author.contains(SEPARATOR)
        }

        /**
         * The sides of each "and" of the channel name on the card, the names its channels might have
         * (e.g. "A", "B and C", "A and B" and "C" for "A and B and C")
         */
        @JvmStatic
        fun getChannelNames(author: String?): List<String> {
            val names = ArrayList<String>()

            if (author == null || !isCandidate(author)) {
                return names
            }

            var index = author.indexOf(SEPARATOR)

            while (index != -1) {
                val first = author.substring(0, index).trim()
                val second = author.substring(index + SEPARATOR.length).trim()

                if (first.isNotEmpty()) {
                    names.add(first)
                }

                if (second.isNotEmpty()) {
                    names.add(second)
                }

                index = author.indexOf(SEPARATOR, index + 1)
            }

            return names
        }

        /**
         * The same channel name, without case (see [.getKey])
         */
        @JvmStatic
        fun isSameName(name: String?, other: String?): Boolean {
            return name != null && other != null && getKey(name) == getKey(other)
        }

        /**
         * The other side of the "and" that has the channel on one side, e.g. "Jesser" for "Sidemen and Jesser" and "Sidemen"
         * @return null when no side is that channel
         */
        @JvmStatic
        fun getOtherChannelName(author: String?, channelName: String?): String? {
            if (author == null || channelName == null || !isCandidate(author)) {
                return null
            }

            var index = author.indexOf(SEPARATOR)

            while (index != -1) {
                val first = author.substring(0, index).trim()
                val second = author.substring(index + SEPARATOR.length).trim()

                if (first.isNotEmpty() && second.isNotEmpty()) {
                    if (isSameName(first, channelName)) {
                        return second
                    }

                    if (isSameName(second, channelName)) {
                        return first
                    }
                }

                index = author.indexOf(SEPARATOR, index + 1)
            }

            return null
        }

        /**
         * The rule, over the names known so far: "X and Y" is a collaboration when it isn't a channel name
         * itself and both sides of one of its "and"s are
         * @return the answer or, while undecided, the name to look up next
         */
        @JvmStatic
        fun judge(author: String?, check: NameCheck): Verdict {
            if (author == null || !isCandidate(author)) {
                return Verdict.NO
            }

            val whole = author.trim()
            val isChannel = check.isChannelName(whole)

            if (isChannel == null) {
                return Verdict.need(whole)
            }

            if (isChannel) {
                return Verdict.NO // one channel with "and" in its name
            }

            // Each "and", in case a collaborator's own name has one
            var index = author.indexOf(SEPARATOR)

            while (index != -1) {
                val first = author.substring(0, index).trim()
                val second = author.substring(index + SEPARATOR.length).trim()

                if (first.isNotEmpty() && second.isNotEmpty()) {
                    val isFirstChannel = check.isChannelName(first)

                    if (isFirstChannel == null) {
                        return Verdict.need(first)
                    }

                    if (isFirstChannel) {
                        val isSecondChannel = check.isChannelName(second)

                        if (isSecondChannel == null) {
                            return Verdict.need(second)
                        }

                        if (isSecondChannel) {
                            return Verdict.YES
                        }
                    }
                }

                index = author.indexOf(SEPARATOR, index + 1)
            }

            return Verdict.NO
        }

        /**
         * A found channel is called exactly that, without case. The rest are only like it (e.g. "Jesser Gaming" for "Jesser").
         */
        @JvmStatic
        fun containsName(names: List<String>, name: String?): Boolean {
            val key = getKey(name)

            for (found in names) {
                if (key == getKey(found)) {
                    return true
                }
            }

            return false
        }

        /**
         * Without case, and the spaces around. YouTube might put a no-break space inside.
         */
        @JvmStatic
        fun getKey(name: String?): String? {
            return if (name != null) name.replace('\u00A0', ' ').trim().lowercase(Locale.ROOT) else null
        }

        /**
         * Lines of the name key, 1 or 0 and the time of the search (see [.writeNames]). A line without the time was saved
         * before the answers had one: as old as can be, so its "not a channel" is searched again.<br></br>
         * A search done while the file was read is newer: an answer already there is kept.
         */
        @JvmStatic
        fun readNames(content: String, answers: MutableMap<String, Answer>) {
            for (line in content.split("\n")) {
                val fields = line.split("\t")

                if ((fields.size != 2 && fields.size != 3) || fields[0].isEmpty()
                    || !(CHANNEL == fields[1] || NOT_CHANNEL == fields[1])) {
                    continue
                }

                answers.putIfAbsent(fields[0], Answer(CHANNEL == fields[1], if (fields.size == 3) parseTime(fields[2]) else 0))
            }
        }

        /**
         * In the order of the map, so the least recently used stay first. The caller holds its lock.
         */
        @JvmStatic
        fun writeNames(answers: Map<String, Answer>): String {
            val content = StringBuilder()

            for ((key, answer) in answers.entries) {
                if (key.contains("\t") || key.contains("\n")) {
                    continue
                }

                content.append(key).append('\t').append(if (answer.isChannel) CHANNEL else NOT_CHANNEL)
                    .append('\t').append(answer.checkedMs).append('\n')
            }

            return content.toString()
        }

        /**
         * @return 0 for a broken time: its "not a channel" is searched again
         */
        private fun parseTime(time: String): Long {
            return try {
                time.toLong()
            } catch (e: NumberFormatException) {
                0
            }
        }
    }
}
