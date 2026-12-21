package com.campsite1191.cove.manager

import android.annotation.SuppressLint
import android.content.Context
import android.util.Log

import com.campsite1191.cove.media.mediaserviceinterfaces.MediaItemService
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaGroup
import com.campsite1191.cove.media.mediaserviceinterfaces.data.VideoCategory
import com.campsite1191.cove.util.helpers.FileHelpers
import com.campsite1191.cove.util.coroutines.Coroutines
import com.campsite1191.cove.config.prefs.CategoryFilterData
import com.campsite1191.cove.util.Utils
import com.campsite1191.cove.media.youtubeapi.service.YouTubeServiceManager
import com.campsite1191.cove.media.youtubeapi.service.internal.MediaServiceData

import java.io.File
import java.util.Collections

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapConcat
import kotlinx.coroutines.flow.zip
import com.campsite1191.cove.util.coroutines.Coroutines.concatMapEager
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.toList

/**
 * Marks or hides music, gaming, sports, news and tech videos in Home, each as its filter is set (see CategoryFilterData).
 * Only with the user's own Data API key (see [isAvailable]).<br></br>
 * Home cards don't carry the category. It's looked up once per video before the row is shown,
 * so the hidden videos never appear, nor do the marked ones without their label, and cached on disk by the video id.<br></br>
 * The category is whatever the uploader picked (e.g. many music mixes are People & Blogs). The lookup also brings
 * the topics YouTube finds in the video itself (e.g. Music), and either one marks or hides the video.<br></br>
 * Whole rows go too, for the hidden categories only: the rows of a hidden topic (e.g. music shelves) and the ones left
 * with a single video or none.<br></br>
 * The Gaming section can drop its non-gaming videos the same way (see [isNonGaming]).<br></br>
 * The player uses the same lookup to tell music videos for Music autoplay (see [isMusic]).
 */
class VideoCategoryManager private constructor(context: Context) {
    private val mContext: Context = context
    private val mItemService: MediaItemService = YouTubeServiceManager.instance().getMediaItemService()
    private val mCategoriesFile: File = File(FileHelpers.getFilesDir(context), CATEGORIES_FILE)
    // Access order, so the least recently seen video is dropped first
    private val mCategoryById: MutableMap<String, VideoCategory> =
        object : LinkedHashMap<String, VideoCategory>(16, 0.75f, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, VideoCategory>?): Boolean {
                return size > MAX_CATEGORIES
            }
        }
    // Videos known without topics whose topic lookup was tried this session (e.g. the key is out of quota), not to repeat it on every load
    private val mTopicLookupTried: MutableSet<String> = HashSet()
    private val mSaveCategories: Runnable = Runnable { Coroutines.runAsync(Runnable { saveCategories() }) }

    init {
        Coroutines.runAsync(Runnable { restoreCategories() })
    }

    /**
     * Some category should be removed from the group or marked in it
     */
    fun isGroupEnabled(groupType: Int): Boolean {
        if (!isAvailable()) {
            return false
        }

        if (groupType == MediaGroup.TYPE_GAMING) {
            return isContentHidden(MediaServiceData.CONTENT_NON_GAMING_GAMING)
        }

        if (groupType != MediaGroup.TYPE_HOME) {
            return false
        }

        for (filter in getFilters()) {
            if (filter.isEnabled(MediaGroup.TYPE_HOME)) {
                return true
            }
        }

        return false
    }

    /**
     * The video found earlier is hidden from the group: by its category or one of its topics in Home, as non-gaming in Gaming
     */
    fun isVideoHidden(videoId: String?, groupType: Int): Boolean {
        val category = getCached(videoId) ?: return false

        if (groupType == MediaGroup.TYPE_GAMING) {
            return isContentHidden(MediaServiceData.CONTENT_NON_GAMING_GAMING) && isNonGaming(category.category, category.topics)
        }

        return isHidden(category.category, category.topics)
    }

    /**
     * The categories the video found earlier is marked with in the group: bits by the index of the filter (see CategoryFilterData.all).
     * Home only.
     */
    fun getMarks(videoId: String?, groupType: Int): Int {
        val category = getCached(videoId)

        if (category == null || groupType != MediaGroup.TYPE_HOME || !isAvailable()) {
            return 0
        }

        return getMarks(category.category, category.topics)
    }

    fun getMarks(category: String?, topics: List<String>?): Int {
        val filters = getFilters()
        var marks = 0

        for (i in filters.indices) {
            if (filters[i].isMarkingEnabled(MediaGroup.TYPE_HOME) && isCategory(i, category, topics)) {
                marks = marks or (1 shl i)
            }
        }

        return marks
    }

    /**
     * The category or one of the topics is hidden from Home
     */
    fun isHidden(category: String?, topics: List<String>?): Boolean {
        val filters = getFilters()

        for (i in filters.indices) {
            if (filters[i].isHidingEnabled(MediaGroup.TYPE_HOME) && isCategory(i, category, topics)) {
                return true
            }
        }

        return false
    }

    /**
     * The category or one of the topics of the video found earlier is music, as the Music category filter sees it
     * (e.g. a mix the uploader put in People & Blogs). Unknown videos aren't.
     */
    fun isMusic(videoId: String?): Boolean {
        val category = getCached(videoId)

        return category != null && isMusic(category.category, category.topics)
    }

    /**
     * The Home row is about a hidden topic (e.g. a music shelf)
     */
    private fun isTopicHidden(groupType: Int, topic: Int): Boolean {
        if (groupType != MediaGroup.TYPE_HOME || topic == MediaGroup.TOPIC_NONE) {
            return false
        }

        for (i in TOPICS.indices) {
            if (TOPICS[i] == topic) {
                return getFilters()[i].isHidingEnabled(MediaGroup.TYPE_HOME)
            }
        }

        return false
    }

    /**
     * Read anew each time: a test may start over with new ones
     */
    private fun getFilters(): Array<CategoryFilterData> {
        return CategoryFilterData.all(mContext)
    }

    /**
     * @return the category found earlier for the video or null
     */
    fun getCachedCategory(videoId: String?): String? {
        val category = getCached(videoId)

        return if (category == null || NO_CATEGORY == category.category) null else category.category
    }

    private fun getCached(videoId: String?): VideoCategory? {
        if (videoId == null) {
            return null
        }

        synchronized(mCategoryById) {
            return mCategoryById[videoId]
        }
    }

    /**
     * Holds each emission until the categories of its videos are known, so the rows are built without the hidden videos
     */
    fun resolveGroups(groups: Flow<List<MediaGroup>>?): Flow<List<MediaGroup>>? {
        if (groups == null) {
            return null
        }

        // The lookups of an emission start while the one before is still held (see HiddenVideoResolver).
        // A row the categories hide isn't dropped: it's kept hidden, to show when they change (see VideoGroup.isCategoryRowHidden).
        return groups.concatMapEager(HiddenVideoResolver.MAX_RESOLVING_EMISSIONS) { mediaGroups ->
            resolve(mediaGroups).map { mediaGroups }
        }
    }

    /**
     * Holds each emission until the categories of its videos are known, so the group is built without the hidden videos
     */
    fun resolveGroup(group: Flow<MediaGroup>?): Flow<MediaGroup>? {
        if (group == null) {
            return null
        }

        return group.flatMapConcat { mediaGroup -> resolve(Collections.singletonList(mediaGroup)).map { mediaGroup } }
    }

    /**
     * Holds until the categories of the videos are known (e.g. the current and the next video of the player, see [isMusic]).
     * The ones known without topics get them, unless their category is music already.
     */
    fun resolveVideos(videoIds: List<String?>): Flow<Boolean> {
        val unknownIds = ArrayList<String>()
        val topicVideoIds = ArrayList<String>()

        getUnknownMusicVideoIds(videoIds, unknownIds, topicVideoIds)

        return resolve(unknownIds, topicVideoIds)
    }

    private fun resolve(mediaGroups: List<MediaGroup?>?): Flow<Boolean> {
        val videoIds = ArrayList<String>()
        val topicVideoIds = ArrayList<String>()

        getUnknownVideoIds(mediaGroups, videoIds, topicVideoIds)

        return resolve(videoIds, topicVideoIds)
    }

    /**
     * The unknown videos get the full lookup. The ones known without topics only get the Data API:
     * the player would only repeat the category they have (e.g. while the key is out of quota).
     */
    private fun resolve(videoIds: List<String>, topicVideoIds: List<String>): Flow<Boolean> {
        if (videoIds.isEmpty() && topicVideoIds.isEmpty()) {
            return flowOf(true)
        }

        return (if (videoIds.isEmpty()) flowOf(true) else resolve(mItemService.getVideoCategoriesObserve(videoIds)))
            .zip(if (topicVideoIds.isEmpty()) flowOf(true) else resolve(mItemService.getVideoTopicsObserve(topicVideoIds))) { _, _ -> true }
    }

    private fun resolve(lookup: Flow<Map<String, VideoCategory>>): Flow<Boolean> {
        return lookup
            .map { categories ->
                onResolved(categories)
                true
            }
            // Show the videos rather than nothing
            .catch { error ->
                Log.e(TAG, String.format("Can't find the categories: %s", error.message))
                emit(true)
            }
    }

    /**
     * @param result the videos not looked up yet
     * @param topicResult the videos found by the player, without topics (e.g. while the key was out of quota)
     */
    private fun getUnknownVideoIds(mediaGroups: List<MediaGroup?>?, result: MutableList<String>, topicResult: MutableList<String>) {
        if (mediaGroups == null) {
            return
        }

        synchronized(mCategoryById) {
            for (mediaGroup in mediaGroups) {
                if (mediaGroup == null) {
                    continue
                }

                val mediaItems = mediaGroup.mediaItems ?: continue

                // The videos of a hidden row don't matter
                if (!isGroupEnabled(mediaGroup.type) || isTopicHidden(mediaGroup.type, mediaGroup.topic)) {
                    continue
                }

                for (item in mediaItems) {
                    val videoId = item?.videoId

                    if (videoId == null) {
                        continue
                    }

                    if (!mCategoryById.containsKey(videoId)) {
                        result.add(videoId)
                    } else if (needsTopics(videoId, mediaGroup.type)) {
                        topicResult.add(videoId)
                    }
                }
            }
        }
    }

    /**
     * @param result the videos not looked up yet
     * @param topicResult the videos found by the player, without topics, whose category isn't music
     */
    private fun getUnknownMusicVideoIds(videoIds: List<String?>, result: MutableList<String>, topicResult: MutableList<String>) {
        synchronized(mCategoryById) {
            for (videoId in videoIds) {
                if (videoId == null || result.contains(videoId) || topicResult.contains(videoId)) {
                    continue
                }

                val category = mCategoryById[videoId]

                if (category == null) {
                    result.add(videoId)
                } else if (category.topics == null && !isMusic(category.category, null) && tryTopicLookup(videoId)) {
                    topicResult.add(videoId)
                }
            }
        }
    }

    /**
     * Found by the player (no topics), not told by the category alone (hidden from Home, gaming in Gaming), not tried this session
     */
    private fun needsTopics(videoId: String, groupType: Int): Boolean {
        val category = mCategoryById[videoId]

        if (category == null || category.topics != null) {
            return false
        }

        if (if (groupType == MediaGroup.TYPE_GAMING) GAMING_CATEGORY == category.category else isHidden(category.category, null)) {
            return false
        }

        return tryTopicLookup(videoId)
    }

    /**
     * The topic lookup of the video wasn't tried this session
     */
    private fun tryTopicLookup(videoId: String): Boolean {
        if (mTopicLookupTried.size > MAX_CATEGORIES) {
            mTopicLookupTried.clear()
        }

        return mTopicLookupTried.add(videoId)
    }

    /**
     * The row isn't shown at all, as its group finds it (see VideoGroup.hideCategoryRowIfNeeded). Its videos are hidden anyway.
     */
    fun isRowHidden(mediaGroup: MediaGroup?): Boolean {
        return isRowHidden(mediaGroup, false)
    }

    /**
     * The row is about a hidden topic, or lost videos and has a single video left or none
     * (e.g. a game genre row left with one People & Blogs video, or only "More music" and mix cards).<br></br>
     * The top row keeps its single video. Other rows only lose their hidden videos.
     */
    fun isRowHidden(mediaGroup: MediaGroup?, isTopRow: Boolean): Boolean {
        if (mediaGroup == null) {
            return false
        }

        val videoIds = ArrayList<String>()

        val mediaItems = mediaGroup.mediaItems

        if (mediaItems != null) {
            for (item in mediaItems) {
                val videoId = item?.videoId

                if (videoId != null) {
                    videoIds.add(videoId)
                }
            }
        }

        return isRowHidden(mediaGroup.type, mediaGroup.topic, videoIds, isTopRow)
    }

    /**
     * The row is about a hidden topic, or lost videos and has a single video left or none (see isRowHidden(MediaGroup, boolean)).
     * Asked again when the filters change (see VideoGroup.refilter).
     * @param videoIds the videos of the row, the cards without one left out
     * @param isTopRow the first row of the section, which keeps its single video
     */
    fun isRowHidden(groupType: Int, topic: Int, videoIds: List<String?>, isTopRow: Boolean): Boolean {
        if (!isGroupEnabled(groupType)) {
            return false
        }

        if (isTopicHidden(groupType, topic)) {
            return true
        }

        var videoCount = 0
        var hiddenCount = 0

        for (videoId in videoIds) {
            videoCount++

            if (isVideoHidden(videoId, groupType)) {
                hiddenCount++
            }
        }

        // A row without hidden videos stays, even when it has a single video or none (e.g. channels)
        if (hiddenCount == 0) {
            return false
        }

        val leftCount = videoCount - hiddenCount

        return leftCount == 0 || (leftCount == 1 && !isTopRow)
    }

    private fun onResolved(categories: Map<String, VideoCategory>?) {
        if (categories == null || categories.isEmpty()) {
            return
        }

        synchronized(mCategoryById) {
            mCategoryById.putAll(categories)
        }

        Utils.postDelayed(mSaveCategories, SAVE_DELAY_MS)
    }

    private fun restoreCategories() {
        val content = FileHelpers.getFileContents(mCategoriesFile) ?: return

        synchronized(mCategoryById) {
            for (line in content.split("\n")) {
                // Video id, category, topics (only when they were looked up)
                val fields = line.split("\t")

                if (fields.size < 2 || fields.size > 3 || fields[0].isEmpty()) {
                    continue
                }

                val topics = if (fields.size == 3) parseTopics(fields[2]) else null

                // Entries found this session are newer
                if ((fields[1].isNotEmpty() || topics != null) && !mCategoryById.containsKey(fields[0])) {
                    mCategoryById[fields[0]] = CachedCategory(fields[1], topics)
                }
            }
        }
    }

    private fun saveCategories() {
        val content = StringBuilder()

        synchronized(mCategoryById) {
            for ((videoId, videoCategory) in mCategoryById.entries) {
                val category = videoCategory.category
                val topics = videoCategory.topics

                // Without topics a video without category is looked up again next session
                if ((NO_CATEGORY == category && topics == null) || !isValidField(category)) {
                    continue
                }

                content.append(videoId).append('\t').append(category)

                if (topics != null) {
                    content.append('\t').append(joinTopics(topics))
                }

                content.append('\n')
            }
        }

        val parent = mCategoriesFile.parentFile

        if (parent != null && (parent.exists() || parent.mkdirs())) {
            FileHelpers.stringToFile(content.toString(), mCategoriesFile)
        }
    }

    /**
     * Fills the cache without a lookup.
     */
    fun setCategoryForTesting(videoId: String, category: String) {
        setCategoryForTesting(videoId, category, null)
    }

    fun setCategoryForTesting(videoId: String, category: String, topics: List<String>?) {
        synchronized(mCategoryById) {
            mCategoryById[videoId] = CachedCategory(category, topics)
        }
    }

    /**
     * @return the videos not looked up yet, then the ones that need topics
     */
    fun getUnknownVideoIdsForTesting(mediaGroup: MediaGroup): List<String> {
        val result = ArrayList<String>()
        val topicResult = ArrayList<String>()
        getUnknownVideoIds(Collections.singletonList(mediaGroup), result, topicResult)
        result.addAll(topicResult)
        return result
    }

    /**
     * @return the videos not looked up yet, then the ones that need topics
     */
    fun getUnknownMusicVideoIdsForTesting(vararg videoIds: String?): List<String> {
        val result = ArrayList<String>()
        val topicResult = ArrayList<String>()
        getUnknownMusicVideoIds(videoIds.toList(), result, topicResult)
        result.addAll(topicResult)
        return result
    }

    fun getCategoriesFileForTesting(): File {
        return mCategoriesFile
    }

    fun saveCategoriesForTesting() {
        saveCategories()
    }

    fun restoreCategoriesForTesting() {
        synchronized(mCategoryById) {
            mCategoryById.clear()
        }

        restoreCategories()
    }

    companion object {
        private val TAG = VideoCategoryManager::class.java.simpleName
        private const val MUSIC_CATEGORY = "Music"
        private const val MUSIC_TOPIC = "Music"
        private const val GAMING_CATEGORY = "Gaming"
        // CATEGORIES, VIDEO_TOPICS and TOPICS go by the index of the filter (see CategoryFilterData.all).
        // The category YouTube gives the video (always in English).
        private val CATEGORIES = arrayOf(MUSIC_CATEGORY, GAMING_CATEGORY, "Sports", "News & Politics", "Science & Technology")
        // The parent topics of the Data API (Wikipedia page names), every sub-genre carries them too (e.g. Electronic_music + Music)
        private val VIDEO_TOPICS = arrayOf(MUSIC_TOPIC, "Video_game_culture", "Sport", "Politics", "Technology")
        // The sub-genres of Video_game_culture. A video about something else with game footage gets the parent alone
        // (e.g. an AI video: Science & Technology, Video_game_culture).
        private val GAME_GENRE_TOPICS = listOf(
            "Action_game", "Action-adventure_game", "Casual_game", "Music_video_game", "Puzzle_video_game",
            "Racing_video_game", "Role-playing_video_game", "Simulation_video_game", "Sports_game", "Strategy_video_game"
        )
        // The topic of a row (none for tech)
        private val TOPICS = intArrayOf(
            MediaGroup.TOPIC_MUSIC, MediaGroup.TOPIC_GAMING, MediaGroup.TOPIC_SPORTS, MediaGroup.TOPIC_NEWS, MediaGroup.TOPIC_NONE
        )
        private const val CATEGORIES_FILE = "videocategory/categories.tsv"
        private const val NO_CATEGORY = "" // the video has no category, don't repeat the lookup this session
        private const val TOPIC_DELIM = "|" // not in Wikipedia page names
        private const val MAX_CATEGORIES = 5_000
        private const val SAVE_DELAY_MS = 10_000L

        @SuppressLint("StaticFieldLeak")
        private var sInstance: VideoCategoryManager? = null

        @JvmStatic
        fun instance(context: Context?): VideoCategoryManager {
            if (sInstance == null) {
                sInstance = VideoCategoryManager(context!!.applicationContext)
            }

            return sInstance!!
        }

        /**
         * The user has entered their own Data API key: the Home categories are hidden only then.
         * The hide options keep their state without one.
         */
        @JvmStatic
        fun isAvailable(): Boolean {
            return MediaServiceData.instance().dataApiKey != null
        }

        /**
         * Neither the Gaming category nor a game genre topic. Every gaming video has one or the other
         * (e.g. a Minecraft video in People & Blogs has Action-adventure_game).
         * Without topics (found by the player, see [needsTopics]) the video stays.
         */
        @JvmStatic
        fun isNonGaming(category: String?, topics: List<String>?): Boolean {
            if (GAMING_CATEGORY == category || topics == null) {
                return false
            }

            for (topic in topics) {
                if (GAME_GENRE_TOPICS.contains(topic)) {
                    return false
                }
            }

            return true
        }

        @JvmStatic
        fun isMusic(category: String?, topics: List<String>?): Boolean {
            return MUSIC_CATEGORY == category || (topics != null && topics.contains(MUSIC_TOPIC))
        }

        /**
         * The category or one of the topics is the one of the filter at the index (see CategoryFilterData.all)
         */
        private fun isCategory(index: Int, category: String?, topics: List<String>?): Boolean {
            return CATEGORIES[index] == category || (topics != null && topics.contains(VIDEO_TOPICS[index]))
        }

        private fun isContentHidden(content: Int): Boolean {
            return MediaServiceData.instance().isContentHidden(content)
        }

        private fun parseTopics(topics: String): List<String> {
            val result = ArrayList<String>()

            for (topic in topics.split(TOPIC_DELIM)) {
                if (topic.isNotEmpty()) {
                    result.add(topic)
                }
            }

            return result
        }

        private fun joinTopics(topics: List<String?>): String {
            val result = StringBuilder()

            for (topic in topics) {
                if (topic == null || topic.isEmpty() || topic.contains(TOPIC_DELIM) || !isValidField(topic)) {
                    continue
                }

                if (result.length > 0) {
                    result.append(TOPIC_DELIM)
                }

                result.append(topic)
            }

            return result.toString()
        }

        private fun isValidField(field: String): Boolean {
            return !field.contains("\t") && !field.contains("\n")
        }
    }

    private class CachedCategory(override val category: String, cachedTopics: List<String>?) : VideoCategory {
        override val topics: List<String>? =
            if (cachedTopics != null) Collections.unmodifiableList(ArrayList(cachedTopics)) else null
    }
}
