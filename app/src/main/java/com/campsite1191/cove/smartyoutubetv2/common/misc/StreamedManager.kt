package com.campsite1191.cove.smartyoutubetv2.common.misc

import android.annotation.SuppressLint
import android.content.Context
import android.util.Log
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaGroup
import com.campsite1191.cove.sharedutils.helpers.FileHelpers
import com.campsite1191.cove.sharedutils.rx.RxHelper
import com.campsite1191.cove.smartyoutubetv2.common.app.models.data.Video
import com.campsite1191.cove.smartyoutubetv2.common.prefs.StreamedData
import com.campsite1191.cove.smartyoutubetv2.common.utils.Utils
import com.campsite1191.cove.media.youtubeapi.service.YouTubeServiceManager
import io.reactivex.Observable
import io.reactivex.subjects.BehaviorSubject
import java.io.File

/**
 * Finds the live streams that ended among the History cards, for the Streamed setting (see StreamedData).
 * Elsewhere the date on the card tells them ("Streamed 2 days ago", see CompactInfo.isStreamed), but History cards come without one.<br/>
 * It's looked up before the cards are shown (see HiddenVideoResolver), a player request per video, while the setting applies to History.
 * It never changes once the stream ended, so it's kept on disk by the video id and looked up once.
 */
class StreamedManager private constructor(context: Context) {
    private val mContext: Context = context
    private val mVideosFile: File
    private var mLookup: Lookup
    // Video id -> it's a live stream that ended. Access order, so the least recently seen video is dropped first.
    private val mIsStreamedById: MutableMap<String, Boolean> = object : LinkedHashMap<String, Boolean>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Boolean>?): Boolean {
            return size > MAX_VIDEOS
        }
    }
    // The videos saved on disk are known
    private val mRestored: BehaviorSubject<Boolean> = BehaviorSubject.create<Boolean>()
    private val mSaveVideos: Runnable = Runnable { RxHelper.runAsync(Runnable { saveVideos() }) }

    fun interface Lookup {
        /**
         * @return video id -> it's a live stream that ended. The live, upcoming and failed videos are left out.
         */
        fun getStreamed(videoIds: List<String>?): Observable<Map<String, Boolean>>
    }

    init {
        mLookup = Lookup { videoIds ->
            YouTubeServiceManager.instance().getMediaItemService().getStreamedObserve(videoIds)
        }
        mVideosFile = File(FileHelpers.getFilesDir(context), VIDEOS_FILE)
        RxHelper.runAsync(Runnable { restoreVideos() })
    }

    /**
     * The cards of the section are looked up: History's, while the setting applies there (see VideoGroup.getFilterSectionId).
     * Not kept: the setting is the account's.
     */
    fun isLookedUp(sectionId: Int): Boolean {
        return sectionId == MediaGroup.TYPE_HISTORY && StreamedData.instance(mContext).isEnabled(sectionId)
    }

    /**
     * Holds until the videos are known (see HiddenVideoResolver).
     * A failed lookup doesn't hold the cards back: they're shown unmarked, and it's tried again with the next ones.
     */
    fun resolve(videoIds: Collection<String?>?): Observable<Boolean> {
        if (videoIds == null || videoIds.isEmpty()) {
            return Observable.just(true)
        }

        return mRestored.take(1).concatMap {
            val unknownIds = getUnknownVideoIds(videoIds)

            if (unknownIds.isEmpty()) {
                Observable.just(true)
            } else {
                mLookup.getStreamed(unknownIds)
                    .map { streamed ->
                        onResolved(streamed)
                        true
                    }
                    // Show the cards rather than nothing
                    .onErrorReturn { error: Throwable ->
                        Log.e(TAG, String.format("Can't find the live streams: %s", error.message))
                        true
                    }
            }
        }
    }

    private fun getUnknownVideoIds(videoIds: Collection<String?>): List<String> {
        val result: MutableSet<String> = LinkedHashSet()

        synchronized(mIsStreamedById) {
            for (videoId in videoIds) {
                if (videoId != null && !mIsStreamedById.containsKey(videoId)) {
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

        synchronized(mIsStreamedById) {
            mIsStreamedById.putAll(streamed)
        }

        Utils.postDelayed(mSaveVideos, SAVE_DELAY_MS)
    }

    /**
     * A lookup found it's a live stream that ended (see resolve)
     */
    fun isStreamed(videoId: String?): Boolean {
        if (videoId == null) {
            return false
        }

        synchronized(mIsStreamedById) {
            return mIsStreamedById[videoId] == true
        }
    }

    /**
     * Looks up with the given one from now on and forgets the videos
     */
    fun resetForTesting(lookup: Lookup) {
        mLookup = lookup

        synchronized(mIsStreamedById) {
            mIsStreamedById.clear()
        }

        mRestored.onNext(true)
    }

    fun getVideosFileForTesting(): File = mVideosFile

    fun saveVideosForTesting() {
        saveVideos()
    }

    fun restoreVideosForTesting() {
        synchronized(mIsStreamedById) {
            mIsStreamedById.clear()
        }

        restoreVideos()
    }

    private fun restoreVideos() {
        val restored: MutableMap<String, Boolean> = LinkedHashMap()

        try {
            val content = FileHelpers.getFileContents(mVideosFile)

            for (line in content?.split("\n") ?: emptyList()) {
                // Video id, it's a live stream that ended
                val fields = line.split("\t")

                if (fields.size == 2 && fields[0].isNotEmpty() && (STREAMED == fields[1] || NOT_STREAMED == fields[1])) {
                    restored[fields[0]] = STREAMED == fields[1]
                }
            }
        } catch (e: RuntimeException) {
            Log.e(TAG, String.format("Can't read %s: %s", mVideosFile, e.message))
        }

        // Always emitted, on the main thread like the lookups: the cards wait for it
        Utils.post(Runnable {
            synchronized(mIsStreamedById) {
                for (entry in restored.entries) {
                    // Found this session meanwhile: the same answer
                    if (!mIsStreamedById.containsKey(entry.key)) {
                        mIsStreamedById[entry.key] = entry.value
                    }
                }
            }

            mRestored.onNext(true)
        })
    }

    private fun saveVideos() {
        val content = StringBuilder()

        synchronized(mIsStreamedById) {
            for (entry in mIsStreamedById.entries) {
                val isStreamed: Boolean? = entry.value

                if (isStreamed == null || entry.key.contains("\t") || entry.key.contains("\n")) {
                    continue
                }

                content.append(entry.key).append('\t').append(if (isStreamed) STREAMED else NOT_STREAMED).append('\n')
            }
        }

        val parent = mVideosFile.parentFile

        if (parent != null && (parent.exists() || parent.mkdirs())) {
            FileHelpers.stringToFile(content.toString(), mVideosFile)
        }
    }

    companion object {
        private const val TAG = "StreamedManager"
        private const val VIDEOS_FILE = "streamed/videos.tsv"
        private const val STREAMED = "1"
        private const val NOT_STREAMED = "0"
        private const val MAX_VIDEOS = 5_000
        private const val SAVE_DELAY_MS = 10_000L
        @SuppressLint("StaticFieldLeak")
        private var sInstance: StreamedManager? = null

        /**
         * Synchronized: the groups are resolved off the main thread (see HiddenVideoResolver) and built on it (see VideoGroup)
         */
        @JvmStatic
        @Synchronized
        fun instance(context: Context?): StreamedManager {
            var instance = sInstance

            if (instance == null) {
                instance = StreamedManager(context!!.applicationContext)
                sInstance = instance
            }

            return instance
        }

        /**
         * A video card the setting reads: the live and upcoming ones are left alone (see VideoGroup), shorts are never streams
         */
        @JvmStatic
        fun isCandidate(video: Video?): Boolean {
            return video != null && video.videoId != null && !video.isChapter && !video.isLive && !video.isUpcoming && !video.isShorts
        }
    }
}
