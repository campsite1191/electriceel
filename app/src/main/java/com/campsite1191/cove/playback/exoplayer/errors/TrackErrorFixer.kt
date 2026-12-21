package com.campsite1191.cove.playback.exoplayer.errors

import android.util.Log
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.datasource.HttpDataSource.InvalidResponseCodeException
import androidx.media3.exoplayer.source.LoadEventInfo
import androidx.media3.exoplayer.source.MediaLoadData
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.exoplayer.source.MediaSourceEventListener
import com.campsite1191.cove.playback.exoplayer.selector.TrackSelectorManager
import com.campsite1191.cove.playback.exoplayer.selector.TrackSelectorUtil
import com.campsite1191.cove.playback.exoplayer.selector.track.AudioTrack
import com.campsite1191.cove.playback.exoplayer.selector.track.MediaTrack
import com.campsite1191.cove.util.helpers.Helpers
import java.io.IOException

class TrackErrorFixer(private val trackSelectorManager: TrackSelectorManager?) : MediaSourceEventListener {
    private var selectionTimeMs = 0L

    /**
     * Of the video in [failedCodecsVideoId], the codecs whose segments its server failed, by [getCodecKey], and when (System
     * #currentTimeMillis): not swapped to again within [FAILED_CODEC_MS] (see [selectDifferentCodec])
     */
    private val failedCodecs = mutableMapOf<String, Long>()
    private var failedCodecsVideoId: String? = null
    private var onHttpError: OnHttpError? = null
    private var liveCheck: LiveCheck? = null
    private var videoId: () -> String? = { null }

    /**
     * The video playing is a live stream
     */
    fun interface LiveCheck {
        fun isLive(): Boolean
    }

    fun interface OnHttpError {
        /**
         * A segment of a track failed with the HTTP code
         *
         * @param track audio, video, text (subtitles) or other (see [trackOf])
         * @param host the server's domain (see PlayerFailure#describeHost), null when not known
         * @param failed the format of the track in use, when it's audio or video
         * @param switched another codec is selected instead
         */
        fun onHttpError(responseCode: Int, track: String, host: String?, failed: Format?, switched: Boolean)
    }

    fun setOnHttpError(listener: OnHttpError?) {
        onHttpError = listener
    }

    fun setLiveCheck(liveCheck: LiveCheck?) {
        this.liveCheck = liveCheck
    }

    fun setVideoId(videoId: () -> String?) {
        this.videoId = videoId
    }

    /**
     * Another codec for the track whose segment failed: a live stream's segment that isn't there (404, e.g. DrLupo's streams, whose
     * last audio segment did so), or one its server failed (500, 503). Not a regular video's 500 or 503: every format of it fails
     * the same (97MSK8B6 #1, #2: AVC answered 503 too, 7 s after VP9 did; 0CW972QK: every format, on three clients), and the swap
     * marked formats that play as failed. Nor a load of another track (e.g. subtitles), which no codec of the media fixes. Nor a codec
     * whose segments the server failed lately (see [selectDifferentCodec]).
     *
     * @param track of the load that failed (see [trackOf]): its own, not its URL's, which names the mime type only in the path of a
     *              YouTube manifest's segments. The app's own manifests have it in the query (mime=audio%2Fwebm, see
     *              YouTubeMPDBuilder), so an audio segment's 404 or 503 swapped the video (Q19MW058 #2: 1080p to 720p, 97MSK8B6 #5:
     *              VP9 to AVC).
     */
    fun fixError(e: Exception, track: String): Boolean = fixError(e, track, null)

    /**
     * See [fixError]
     *
     * @param loaded the format the failed load was of (see MediaLoadData#trackFormat), null when not known: the track in use's then
     */
    fun fixError(e: Exception, track: String, loaded: Format?): Boolean {
        if (e !is InvalidResponseCodeException) {
            return false
        }

        val isAudio = TRACK_AUDIO == track

        if (!isAudio && TRACK_VIDEO != track) {
            return false
        }

        val responseCode = e.responseCode
        val isLive = liveCheck?.isLive() == true
        val isServerError = isLive && (responseCode == 503 || responseCode == 500)

        if (responseCode != 404 && !isServerError) {
            return false
        }

        // Remembered whether it's swapped now or not (e.g. a swap a moment ago): its server fails it
        if (isServerError) {
            rememberFailedCodec(loaded, isAudio)
        }

        if (System.currentTimeMillis() - selectionTimeMs < BLACKLIST_CHECK_MS) {
            return false
        }

        return selectDifferentCodec(isAudio)
    }

    /**
     * The codec of the load that failed on the server: not swapped back to for [FAILED_CODEC_MS], for this video. Another video's are
     * forgotten.
     *
     * @param loaded the load's format, null when not known: the track in use's
     */
    private fun rememberFailedCodec(loaded: Format?, isAudio: Boolean) {
        val videoId = videoId()

        if (!Helpers.equals(videoId, failedCodecsVideoId)) {
            failedCodecs.clear()
            failedCodecsVideoId = videoId
        }

        var failed = loaded

        if (failed == null || failed.codecs == null) {
            val current =
                getSelectedTrack(if (isAudio) trackSelectorManager?.getAudioTracks() else trackSelectorManager?.getVideoTracks())
            failed = current?.format
        }

        val key = getCodecKey(failed, isAudio)

        if (key != null) {
            failedCodecs[key] = System.currentTimeMillis()
        }
    }

    /**
     * Its server failed the codec of this video within [FAILED_CODEC_MS] (see [rememberFailedCodec])
     */
    private fun isFailedLately(format: Format?, isAudio: Boolean): Boolean {
        val key = getCodecKey(format, isAudio)
        val failedMs =
            if (key != null && Helpers.equals(videoId(), failedCodecsVideoId)) failedCodecs[key] else null

        return failedMs != null && System.currentTimeMillis() - failedMs < FAILED_CODEC_MS
    }

    private fun selectDifferentCodec(isAudio: Boolean): Boolean {
        if (System.currentTimeMillis() - selectionTimeMs < BLACKLIST_CLEAR_MS) {
            return false
        }

        val tracks = (if (isAudio) trackSelectorManager?.getAudioTracks() else trackSelectorManager?.getVideoTracks())
            ?: return false

        val currentTrack = getSelectedTrack(tracks) ?: return false
        val currentFormat = currentTrack.format ?: return false
        if (currentFormat.codecs == null) {
            return false
        }

        // A swap goes to the next below the playing track in the policy ranking: never back up to a higher
        // one, whose codec may be the failed one. The video list is already in policy order; the audio list
        // is sorted by it here (its dialog order is by language).
        val orderedTracks = tracks.toMutableList()

        if (isAudio) {
            orderedTracks.sortWith { track1: MediaTrack, track2: MediaTrack ->
                AudioTrack.compareByPolicy(track2, track1)
            }
        }

        var afterCurrent = false

        for (track in orderedTracks) {
            val format = track.format ?: continue

            if (track === currentTrack) {
                afterCurrent = true
                continue
            }

            if (!afterCurrent) {
                continue
            }

            // Voice boost is opt-in. The new track becomes the origin for later matches. Not a codec its server failed lately (see
            // [rememberFailedCodec]): every one did, it's left to the loader's retries. RFH1606Q #53-#67: a live HLS stream's audio 503'd
            // about once a minute, and the swaps went back and forth between its two AAC renditions, 6 times with a ~0.8 s rebuffer each.
            // Audio also stays within the playing track's language.
            if (isOtherCodec(currentFormat, format, isAudio) &&
                (!isAudio || Helpers.equals(
                    TrackSelectorUtil.languageBase(format.language),
                    TrackSelectorUtil.languageBase(currentFormat.language)
                )) &&
                !TrackSelectorUtil.isUnwantedVb(currentFormat, format) && !isFailedLately(format, isAudio)
            ) {
                trackSelectorManager?.selectTrack(track)
                selectionTimeMs = System.currentTimeMillis()
                return true
            }
        }

        return false
    }

    override fun onLoadError(
        windowIndex: Int,
        mediaPeriodId: MediaSource.MediaPeriodId?,
        loadEventInfo: LoadEventInfo,
        mediaLoadData: MediaLoadData,
        error: IOException,
        wasCanceled: Boolean
    ) {
        if (error !is InvalidResponseCodeException) {
            return
        }

        val track = trackOf(mediaLoadData, error.dataSpec.uri.toString())
        val failed = when (track) {
            TRACK_AUDIO -> getSelectedTrack(trackSelectorManager?.getAudioTracks())
            TRACK_VIDEO -> getSelectedTrack(trackSelectorManager?.getVideoTracks())
            else -> null
        }

        val switched = fixError(error, track, mediaLoadData.trackFormat)

        onHttpError?.onHttpError(
            error.responseCode,
            track,
            describeHost(error.dataSpec.uri.host),
            failed?.format,
            switched
        )
    }

    companion object {
        const val TRACK_AUDIO = "audio"
        const val TRACK_VIDEO = "video"

        /**
         * Subtitles
         */
        const val TRACK_TEXT = "text"

        /**
         * Not of a track (e.g. a manifest), or not known
         */
        const val TRACK_OTHER = "other"

        private val KNOWN_DOMAINS = arrayOf("googlevideo.com", "youtube.com")
        private const val HOST_OTHER = "other"

        private const val BLACKLIST_CHECK_MS = 1_000
        private const val BLACKLIST_CLEAR_MS = 10_000

        /**
         * A codec whose segments a live stream's server failed (500, 503) this recently isn't swapped back to (see [failedCodecs]):
         * RFH1606Q #1-#4 answered 503 every 15-20 s on both codecs, and VP9 and AVC swapped back and forth 20 times in 7 min
         */
        private const val FAILED_CODEC_MS = 5 * 60 * 1_000L

        /**
         * What a swap tells apart (see [isOtherCodec]): of a video, its codec family and size, e.g. "video vp9 1080"; of an audio, its
         * codec string, e.g. "audio mp4a.40.2". Null when not known.
         */
        private fun getCodecKey(format: Format?, isAudio: Boolean): String? {
            val failed = format ?: return null
            val codecs = failed.codecs ?: return null

            return if (isAudio) {
                "audio $codecs"
            } else {
                "video ${TrackSelectorUtil.codecNameShort(codecs)} ${maxOf(failed.width, failed.height)}"
            }
        }

        private fun getSelectedTrack(tracks: Set<MediaTrack>?): MediaTrack? = tracks?.firstOrNull { it.isSelected }

        /**
         * Another codec than the one in use. Of a video, another family (AVC, VP9, AV1) of the same size: a codec string alone tells
         * AVC's profiles apart, so a 1080p AVC's failure picked a 720p one (Q19MW058 #2). Of an audio, another codec string (e.g. AAC's
         * HE profile for its LC one), as before: an audio has no size.
         */
        @JvmStatic
        fun isOtherCodec(current: Format, other: Format, isAudio: Boolean): Boolean {
            val currentCodecs = current.codecs ?: return false
            val otherCodecs = other.codecs ?: return false

            if (isAudio) {
                return currentCodecs != otherCodecs
            }

            return !Helpers.equals(
                TrackSelectorUtil.codecNameShort(currentCodecs),
                TrackSelectorUtil.codecNameShort(otherCodecs)
            ) && maxOf(current.width, current.height) == maxOf(other.width, other.height)
        }

        /**
         * Of a load: audio, video, text (subtitles) or other (e.g. a manifest). By the track it loads for, else its format: the URL
         * names the mime type of a DASH segment only, so every SABR request was other, like a subtitle's. Muxed (the URL list's) is
         * video. The URL names it in its path (a YouTube manifest's segment) or its query (the app's own manifests', see
         * YouTubeMPDBuilder).
         */
        @JvmStatic
        fun trackOf(data: MediaLoadData?, url: String): String {
            if (data != null) {
                when (data.trackType) {
                    C.TRACK_TYPE_AUDIO -> return TRACK_AUDIO
                    C.TRACK_TYPE_VIDEO, C.TRACK_TYPE_DEFAULT -> return TRACK_VIDEO
                    C.TRACK_TYPE_TEXT -> return TRACK_TEXT
                }

                // E.g. a sideloaded subtitle's (see SingleSampleMediaPeriod): its type is unknown, its format isn't
                val mimeType = data.trackFormat?.sampleMimeType

                if (MimeTypes.isText(mimeType)) {
                    return TRACK_TEXT
                } else if (MimeTypes.isAudio(mimeType)) {
                    return TRACK_AUDIO
                } else if (MimeTypes.isVideo(mimeType)) {
                    return TRACK_VIDEO
                }
            }

            return when {
                Helpers.containsAny(url, "mime/audio", "mime=audio") -> TRACK_AUDIO
                Helpers.containsAny(url, "mime/video", "mime=video") -> TRACK_VIDEO
                else -> TRACK_OTHER
            }
        }

        /**
         * Of a server's name, its domain only: googlevideo.com (the media), youtube.com (e.g. subtitles), else other. Not the server
         * itself: its name says where the user is. Null when not known.
         */
        @JvmStatic
        fun describeHost(host: String?): String? {
            if (host == null || host.isEmpty()) {
                return null
            }

            val name = host.lowercase(java.util.Locale.US)

            for (domain in KNOWN_DOMAINS) {
                if (name == domain || name.endsWith(".$domain")) {
                    return domain
                }
            }

            return HOST_OTHER
        }
    }
}
