package com.campsite1191.cove.playback.models.controllers

import android.util.Log
import androidx.annotation.Nullable
import com.campsite1191.cove.config.prefs.CensoredWordsData
import com.campsite1191.cove.config.prefs.common.DataChangeBase.OnDataChange
import com.campsite1191.cove.di.CensoredWordsDataEntryPoint
import com.campsite1191.cove.media.googlecommon.common.helpers.DefaultHeaders
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaItemFormatInfo
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaSubtitle
import com.campsite1191.cove.model.Video
import com.campsite1191.cove.playback.exoplayer.other.CensoredWords
import com.campsite1191.cove.playback.exoplayer.other.CensoredWords.Range
import com.campsite1191.cove.playback.exoplayer.selector.FormatItem
import com.campsite1191.cove.playback.models.BasePlayerController
import com.campsite1191.cove.util.coroutines.Coroutines
import com.campsite1191.cove.util.coroutines.Coroutines.subscribe
import com.campsite1191.cove.util.helpers.Helpers
import com.campsite1191.cove.util.okhttp.OkHttpManager
import com.campsite1191.cove.view.PlaybackView
import java.io.IOException
import kotlinx.coroutines.Job
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

/**
 * Mutes the words YouTube's automatic captions censor, if enabled (see CensoredWordsData).<br/>
 * The times come from the automatic captions of the video's own language, fetched apart from the subtitles shown,
 * so it works with subtitles off. Videos without automatic captions (and live streams) play as they are.
 */
class CensoredWordsController :
    BasePlayerController(),
    OnDataChange {
    private var dataValue: CensoredWordsData? = null
    private var videoIdValue: String? = null
    private var captionUrlValue: String? = null

    // Of mVideoId, null until fetched
    private var rangesValue: List<Range>? = null
    private var rangesAction: Job? = null

    // The times are when the original audio says the words
    private var isDubbedAudio = false

    override fun onInit() {
        dataValue = CensoredWordsDataEntryPoint.from(contextValue)
        dataValue?.registerOnChange(this)
    }

    /**
     * Call before the player opens the video
     */
    fun onFormatInfo(video: Video, formatInfo: MediaItemFormatInfo) {
        if (!Helpers.equals(videoIdValue, video.videoId)) {
            Coroutines.disposeActions(rangesAction)
            videoIdValue = video.videoId
            rangesValue = null
        }

        captionUrlValue = if (formatInfo.isLive) null else findCaptionUrl(formatInfo.subtitles)
        loadRanges()
    }

    override fun onVideoLoaded(item: Video?) {
        // The player drops them when it opens a video
        applyRanges()
    }

    override fun onTrackChanged(track: FormatItem?) {
        if (track != null && track.type == FormatItem.TYPE_AUDIO) {
            // E.g. "de (dubbed-auto)". Kept from here: asking the player while it opens a video sets up its track lists too early.
            isDubbedAudio = Helpers.contains(track.language, "dubbed")
            applyRanges()
        }
    }

    override fun onDataChange() {
        loadRanges()
        applyRanges()
    }

    private fun loadRanges() {
        val data = dataValue ?: return
        val captionUrl = captionUrlValue ?: return

        if (!data.isMuteEnabled || rangesValue != null || Coroutines.isAnyActionRunning(rangesAction)) {
            return
        }

        val videoId = videoIdValue

        rangesAction = Coroutines.fromCallable { fetchRanges(captionUrl) }
            .subscribe(
                { ranges ->
                    if (!Helpers.equals(videoId, videoIdValue)) {
                        return@subscribe
                    }

                    Log.d(TAG, String.format("%s: %s censored words", videoId, ranges.size))
                    rangesValue = ranges
                    applyRanges()
                },
                { error -> Log.e(TAG, String.format("%s: can't load the automatic captions: %s", videoId, error.message)) }
            )
    }

    private fun applyRanges() {
        val data = dataValue ?: return
        val player: PlaybackView = playerProp ?: return

        // Whatever the video: the player may still play the previous one while the next one loads
        if (!data.isMuteEnabled || isDubbedAudio) {
            player.updateMuteRanges(null)
            return
        }

        val video = videoProp
        if (video != null && Helpers.equals(video.videoId, videoIdValue)) {
            player.updateMuteRanges(rangesValue)
        }
    }

    private fun fetchRanges(url: String): List<Range> {
        OkHttpManager.instance.doGetRequest(url, mapOf("User-Agent" to DefaultHeaders.APP_USER_AGENT)).use { response ->
            if (!response.isSuccessful) {
                throw IOException("HTTP " + response.code)
            }

            return CensoredWords.findRanges(requireNotNull(response.body).string())
        }
    }

    private fun findCaptionUrl(subtitles: List<MediaSubtitle>?): String? {
        if (subtitles == null) {
            return null
        }

        for (subtitle in subtitles) {
            val url = subtitle.baseUrl

            if (TYPE_ASR == subtitle.type && url != null && !url.contains(PARAM_TRANSLATED) && !url.contains(PARAM_VARIANT_DUB)) {
                return url.toHttpUrlOrNull()
                    ?.newBuilder()
                    ?.setQueryParameter("fmt", CensoredWords.CAPTION_FORMAT)
                    ?.build()
                    ?.toString()
                    ?: url
            }
        }

        return null
    }

    companion object {
        private val TAG = CensoredWordsController::class.java.simpleName
        private const val TYPE_ASR = "asr" // automatic speech recognition

        // Translated tracks are marked automatic too
        private const val PARAM_TRANSLATED = "tlang="

        // The automatic captions of a dubbed audio track
        private const val PARAM_VARIANT_DUB = "variant=timing-optimized"
    }
}
