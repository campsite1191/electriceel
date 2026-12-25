package com.campsite1191.cove.manager

import android.content.Context
import android.util.Log
import com.campsite1191.cove.config.prefs.StreamedData
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaGroup
import com.campsite1191.cove.media.youtubeapi.service.YouTubeServiceManager
import com.campsite1191.cove.model.Video
import com.campsite1191.cove.util.Utils
import com.campsite1191.cove.util.coroutines.Coroutines
import com.campsite1191.cove.util.helpers.FileHelpers
import dagger.Lazy
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapConcat
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.take
import java.util.concurrent.locks.ReentrantLock
import kotlin.concurrent.withLock

/**
 * Finds the live streams that ended among the History cards, for the Streamed setting (see StreamedData).
 * Elsewhere the date on the card tells them ("Streamed 2 days ago", see CompactInfo.isStreamed), but History cards come without one.<br/>
 * It's looked up before the cards are shown (see HiddenVideoResolver), a player request per video, while the setting applies to History.
 * It never changes once the stream ended, so it's kept on disk by the video id and looked up once.
 */
@Singleton
class StreamedManager @Inject constructor(
    @ApplicationContext context: Context,
    // Lazy: the app preferences reach the media service manager, which needs this manager (through HiddenVideoResolver), and the
    // streamed data reads the app preferences. A direct dependency would cycle back and hang.
    private val streamedData: Lazy<StreamedData>
) {
    private val videosFile: File
    private var lookup: Lookup

    // Video id -> it's a live stream that ended. Access order, so the least recently seen video is dropped first.
    private val isStreamedByIdLock = ReentrantLock()
    private val isStreamedById: MutableMap<String, Boolean> = object : LinkedHashMap<String, Boolean>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Boolean>?): Boolean = size > MAX_VIDEOS
    }

    // The videos saved on disk are known
    private val restoredSignal = MutableSharedFlow<Boolean>(replay = 1)
    private val saveVideos: Runnable = { Coroutines.runAsync({ saveVideos() }) }

    fun interface Lookup {
        /**
         * @return video id -> it's a live stream that ended. The live, upcoming and failed videos are left out.
         */
        fun getStreamed(videoIds: List<String>?): Flow<Map<String, Boolean>>
    }

    init {
        lookup = Lookup { videoIds ->
            YouTubeServiceManager.instance.mediaItemService.getStreamedObserve(videoIds)
        }
        videosFile = File(FileHelpers.getFilesDir(context), VIDEOS_FILE)
        Coroutines.runAsync({ restoreVideos() })
    }

    /**
     * The cards of the section are looked up: History's, while the setting applies there (see VideoGroup.getFilterSectionId).
     * Not kept: the setting is the account's.
     */
    fun isLookedUp(sectionId: Int): Boolean = sectionId == MediaGroup.TYPE_HISTORY && streamedData.get().isEnabled(sectionId)

    /**
     * Holds until the videos are known (see HiddenVideoResolver).
     * A failed lookup doesn't hold the cards back: they're shown unmarked, and it's tried again with the next ones.
     */
    fun resolve(videoIds: Collection<String?>?): Flow<Boolean> {
        if (videoIds == null || videoIds.isEmpty()) {
            return flowOf(true)
        }

        return restoredSignal.take(1).flatMapConcat {
            val unknownIds = getUnknownVideoIds(videoIds)

            if (unknownIds.isEmpty()) {
                flowOf(true)
            } else {
                lookup.getStreamed(unknownIds)
                    .map { streamed ->
                        onResolved(streamed)
                        true
                    }
                    // Show the cards rather than nothing
                    .catch { error ->
                        Log.e(TAG, String.format("Can't find the live streams: %s", error.message))
                        emit(true)
                    }
            }
        }
    }

    private fun getUnknownVideoIds(videoIds: Collection<String?>): List<String> {
        val result: MutableSet<String> = LinkedHashSet()

        (isStreamedByIdLock).withLock {
            for (videoId in videoIds) {
                if (videoId != null && !isStreamedById.containsKey(videoId)) {
                    result.add(videoId)
                }
            }
        }

        return ArrayList(result)
    }

    private fun onResolved(streamed: Map<String, Boolean>?) {
        if (streamed == null || streamed.isEmpty()) {
            return
        }

        (isStreamedByIdLock).withLock {
            isStreamedById.putAll(streamed)
        }

        Utils.postDelayed(saveVideos, SAVE_DELAY_MS)
    }

    /**
     * A lookup found it's a live stream that ended (see resolve)
     */
    fun isStreamed(videoId: String?): Boolean {
        if (videoId == null) {
            return false
        }

        (isStreamedByIdLock).withLock {
            return isStreamedById[videoId] == true
        }
    }

    /**
     * Looks up with the given one from now on and forgets the videos
     */
    fun resetForTesting(lookup: Lookup) {
        this.lookup = lookup

        (isStreamedByIdLock).withLock {
            isStreamedById.clear()
        }

        restoredSignal.tryEmit(true)
    }

    val videosFileForTesting: File get() = videosFile

    fun saveVideosForTesting() {
        saveVideos()
    }

    fun restoreVideosForTesting() {
        (isStreamedByIdLock).withLock {
            isStreamedById.clear()
        }

        restoreVideos()
    }

    private fun restoreVideos() {
        val restored: MutableMap<String, Boolean> = LinkedHashMap()

        try {
            val content = FileHelpers.getFileContents(videosFile)

            for (line in content?.split("\n") ?: emptyList()) {
                // Video id, it's a live stream that ended
                val fields = line.split("\t")

                if (fields.size == 2 && fields[0].isNotEmpty() && (STREAMED == fields[1] || NOT_STREAMED == fields[1])) {
                    restored[fields[0]] = STREAMED == fields[1]
                }
            }
        } catch (e: RuntimeException) {
            Log.e(TAG, String.format("Can't read %s: %s", videosFile, e.message))
        }

        // Always emitted, on the main thread like the lookups: the cards wait for it
        Utils.post(
            {
                (isStreamedByIdLock).withLock {
                    for (entry in restored.entries) {
                        // Found this session meanwhile: the same answer
                        if (!isStreamedById.containsKey(entry.key)) {
                            isStreamedById[entry.key] = entry.value
                        }
                    }
                }

                restoredSignal.tryEmit(true)
            }
        )
    }

    private fun saveVideos() {
        val content = StringBuilder()

        (isStreamedByIdLock).withLock {
            for (entry in isStreamedById.entries) {
                val isStreamed: Boolean? = entry.value

                if (isStreamed == null || entry.key.contains("\t") || entry.key.contains("\n")) {
                    continue
                }

                content.append(entry.key).append('\t').append(if (isStreamed) STREAMED else NOT_STREAMED).append('\n')
            }
        }

        val parent = videosFile.parentFile

        if (parent != null && (parent.exists() || parent.mkdirs())) {
            FileHelpers.stringToFile(content.toString(), videosFile)
        }
    }

    companion object {
        private const val TAG = "StreamedManager"
        private const val VIDEOS_FILE = "streamed/videos.tsv"
        private const val STREAMED = "1"
        private const val NOT_STREAMED = "0"
        private const val MAX_VIDEOS = 5_000
        private const val SAVE_DELAY_MS = 10_000L

        /**
         * A video card the setting reads: the live and upcoming ones are left alone (see VideoGroup), shorts are never streams
         */
        fun isCandidate(video: Video?): Boolean = video != null && video.videoId != null && !video.isChapter && !video.isLive && !video.isUpcoming && !video.isShorts
    }
}
