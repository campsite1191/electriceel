package com.campsite1191.cove.media.youtubeapi.videoinfo

import android.os.SystemClock
import android.util.Log
import com.campsite1191.cove.media.googlecommon.common.api.FileApi
import com.campsite1191.cove.media.googlecommon.common.helpers.RetrofitHelper
import com.campsite1191.cove.media.youtubeapi.app.AppService
import com.campsite1191.cove.media.youtubeapi.app.PoTokenGate
import com.campsite1191.cove.media.youtubeapi.formatbuilders.utils.MediaFormatUtils
import com.campsite1191.cove.media.youtubeapi.service.internal.FormatInfoWrapper
import com.campsite1191.cove.media.youtubeapi.service.internal.MediaServiceData
import com.campsite1191.cove.media.youtubeapi.videoinfo.DashInfoApi
import com.campsite1191.cove.media.youtubeapi.videoinfo.FetchStages
import com.campsite1191.cove.media.youtubeapi.videoinfo.models.DashInfo
import com.campsite1191.cove.media.youtubeapi.videoinfo.models.DashInfoContent
import com.campsite1191.cove.media.youtubeapi.videoinfo.models.DashInfoHeaders
import com.campsite1191.cove.media.youtubeapi.videoinfo.models.DashInfoSabr
import com.campsite1191.cove.media.youtubeapi.videoinfo.models.DashInfoUrl
import com.campsite1191.cove.media.youtubeapi.videoinfo.models.VideoInfo
import com.campsite1191.cove.media.youtubeapi.videoinfo.models.VideoUrlHolder
import com.campsite1191.cove.media.youtubeapi.videoinfo.models.formats.AdaptiveVideoFormat
import com.campsite1191.cove.media.youtubeapi.videoinfo.models.formats.VideoFormat
import com.campsite1191.cove.util.helpers.Helpers
import java.io.IOException
import java.io.InterruptedIOException
import java.net.URI
import java.net.URISyntaxException
import retrofit2.Response
import java.util.concurrent.locks.ReentrantLock
import kotlin.concurrent.withLock

abstract class VideoInfoServiceBase protected constructor() {
    private val dashInfoApi: DashInfoApi
    private val fileApi: FileApi

    @get:JvmName("getMAppService")
    protected val appService: AppService

    init {
        appService = AppService.instance
        dashInfoApi = RetrofitHelper.create(DashInfoApi::class.java)
        fileApi = RetrofitHelper.create(FileApi::class.java)
    }

    protected fun transformFormats(videoInfo: VideoInfo?) {
        if (videoInfo == null || videoInfo.isUnplayable()) {
            return
        }

        // The warm-up's n-function may still load (see TclChallengeProvider#prepare)
        FetchStages.time("decipher", FormatInfoWrapper.warmUpDetail(FormatInfoWrapper.WARM_UP_PLAYER_DATA, null)) {
            decipherFormats(videoInfo)
            null
        }

        if (videoInfo.isLive()) {
            Log.d(TAG, "Enable seeking support on live streams...")
            videoInfo.sync(FetchStages.time("dash info", null) { getDashInfo(videoInfo) })
        }

        videoInfo.updateVisitorCookie(dataProp.visitorCookie)
    }

    private fun decipherFormats(videoInfo: VideoInfo) {
        val adaptiveFormats: List<VideoFormat>? = videoInfo.adaptiveFormatsProp
        val regularFormats: List<VideoFormat>? = videoInfo.regularFormats

        val urlHolders = ArrayList<VideoUrlHolder>()
        if (adaptiveFormats != null) {
            for (videoFormat in adaptiveFormats) {
                urlHolders.add(videoFormat.urlHolder)
            }
        }
        if (regularFormats != null) {
            for (videoFormat in regularFormats) {
                urlHolders.add(videoFormat.urlHolder)
            }
        }
        urlHolders.add(videoInfo.urlHolder)

        val result = appService.bulkSigExtract(videoInfo.client, extractNParams(urlHolders), extractSParams(urlHolders))

        if (result != null) {
            val nParams = result.first
            val signatures = result.second

            applyNParams(urlHolders, nParams)
            applySignatures(urlHolders, signatures)
        }

        val poToken = PoTokenGate.getPoToken(requireNotNull(videoInfo.client), requireNotNull(videoInfo.videoDetailsProp).videoIdProp)
        videoInfo.updatePoToken(poToken)
        applySessionPoToken(urlHolders, poToken)
    }

    companion object {
        private val TAG = VideoInfoServiceBase::class.java.simpleName

        /**
         * The detail of the stages of the dash info's second try (see getDashInfo)
         */
        private const val DASH_INFO_RETRY = "retry"

        /**
         * The SABR live head's first try is cut this soon, the one made again when it was gets SABR_HEAD_TRY_MS (see getDashInfoSabr).
         * 3GA34NQZ N6Sqn8meBKQ: the first try took 6.0 s and the one after it answered in 1.7 s, a 16.5 s start.
         */
        private const val SABR_HEAD_FIRST_TRY_MS = 2_500L
        private const val SABR_HEAD_TRY_MS = 5_000L

        /**
         * A media server whose SABR live head timed out on both tries isn't asked for it again this long: the fetch goes on without the
         * head at once, as it did after the 7.5 s of the two tries (see getDashInfoSabr). electriceel VE0X8AY2, XFJS9T69, XG5MGK7R: one
         * live stream opened three times in twenty minutes paid the 7.5 s each time, on a server that answered none of them.
         */
        private const val SABR_HEAD_SKIP_MS = 5 * 60_000L

        /**
         * By media server (the SABR URL's host): when its live head last timed out on both tries, elapsed realtime. Guarded by itself.
         */
        private val sabrHeadTimeouts = HashMap<String, Long>()
        private val sabrHeadTimeoutsLock = ReentrantLock()
        private const val HTTP_FORBIDDEN = 403

        private fun extractSParams(urlHolders: List<VideoUrlHolder>): List<String?> {
            val result = ArrayList<String?>()

            for (urlHolder in urlHolders) {
                result.add(urlHolder.signatureParam)
            }

            return result
        }

        private fun applySignatures(urlHolders: List<VideoUrlHolder>, signatures: List<String?>?) {
            if (signatures == null) {
                return
            }

            if (signatures.size != urlHolders.size) {
                throw IllegalStateException("Sizes of urlHolders and signatures should match!")
            }

            for (i in urlHolders.indices) {
                urlHolders[i].updateSignature(signatures[i])
            }
        }

        private fun extractNParams(urlHolders: List<VideoUrlHolder>): List<String?> {
            val result = ArrayList<String?>()

            for (urlHolder in urlHolders) {
                result.add(urlHolder.nParam)
                // All throttled strings has same values
            }

            return result
        }

        private fun applyNParams(urlHolders: List<VideoUrlHolder>, nParams: List<String?>?) {
            if (nParams == null || nParams.isEmpty()) {
                return
            }

            // All throttled strings has same values
            val sameSize = nParams.size == urlHolders.size

            for (i in urlHolders.indices) {
                urlHolders[i].updateNParam(nParams[if (sameSize) i else 0])
            }
        }

        private fun applySessionPoToken(urlHolders: List<VideoUrlHolder>, poToken: String?) {
            if (poToken == null) {
                return
            }

            for (i in urlHolders.indices) {
                urlHolders[i].updatePoToken(poToken)
            }
        }

        /**
         * How long ago the server's SABR live head timed out on both tries, within SABR_HEAD_SKIP_MS: -1 for not within it, or no server
         */
        private fun getSabrHeadTimedOutAgoMs(host: String?): Long {
            if (host == null) {
                return -1
            }

            (sabrHeadTimeoutsLock).withLock {
                val atMs = sabrHeadTimeouts[host]
                val agoMs = if (atMs != null) SystemClock.elapsedRealtime() - atMs else -1L

                if (agoMs >= SABR_HEAD_SKIP_MS) {
                    sabrHeadTimeouts.remove(host)
                    return -1
                }

                return agoMs
            }
        }

        private fun noteSabrHeadTimedOut(host: String?) {
            if (host == null) {
                return
            }

            (sabrHeadTimeoutsLock).withLock {
                // A few servers a run: the ones before were of streams long gone
                if (sabrHeadTimeouts.size >= 16) {
                    sabrHeadTimeouts.clear()
                }

                sabrHeadTimeouts[host] = SystemClock.elapsedRealtime()
            }
        }

        /**
         * The URL's host, null when it has none or can't be read
         */
        private fun getHost(url: String?): String? {
            if (url == null) {
                return null
            }

            try {
                return URI(url).host
            } catch (e: URISyntaxException) {
                return null
            }
        }

        internal val dataProp: MediaServiceData get() = MediaServiceData.instance
    }

    private fun getDashInfoUrl(url: String?): DashInfoUrl? {
        if (url == null) {
            return null
        }

        return RetrofitHelper.get(dashInfoApi.getDashInfoUrl(url))
    }

    private fun getDashInfoContent(url: String?): DashInfoContent? {
        if (url == null) {
            return null
        }

        return RetrofitHelper.get(dashInfoApi.getDashInfoContent(url))
    }

    private fun getDashInfoHeaders(url: String?): DashInfoHeaders? {
        if (url == null) {
            return null
        }

        // Range doesn't work???
        // return RetrofitHelper.getHeaders(mFileApi.getHeaders(url + SMALL_RANGE));
        val response = RetrofitHelper.getResponse(fileApi.getHeaders(url))

        if (response != null && response.code() == HTTP_FORBIDDEN) {
            throw FormatUrlRefusedException(response.code())
        }

        return DashInfoHeaders(response?.headers())
    }

    private fun getDashInfo(videoInfo: VideoInfo?): DashInfo? {
        if (videoInfo == null || videoInfo.adaptiveFormatsProp == null || requireNotNull(videoInfo.adaptiveFormatsProp).isEmpty()) {
            return null
        }

        val probe = SabrHeadProbe()
        var info = getCumulativeDashInfo(videoInfo, null, probe)

        // Do retry. Sometimes the previous try failed? Not after a SABR head that timed out: it made its own second try already (see
        // getDashInfoSabr), and a third doesn't answer either (4ZGGSAYY wzyn3HDnymg: two probes of 5 s each before the start went on
        // without it, left at 22.8 s).
        if (!probe.isTimedOut &&
            (info == null || info.segmentDurationUsProp <= 0 || info.startTimeMsValue <= 0 || info.startSegmentNumProp < 0)
        ) {
            info = getCumulativeDashInfo(videoInfo, DASH_INFO_RETRY, probe)
        }

        return info
    }

    /**
     * Of a fetch's dash info: whether its SABR head probe timed out (see getDashInfoSabr)
     */
    private class SabrHeadProbe {
        var isTimedOut = false
    }

    /**
     * Each request is a stage of the fetch's "dash info" (one took 1.2 s, against 0.2 s for the others): the headers, then the segment
     * when they don't say, then its content
     *
     * @param detail of the stages: [DASH_INFO_RETRY] for the second try
     */
    private fun getCumulativeDashInfo(videoInfo: VideoInfo, detail: String?, probe: SabrHeadProbe): DashInfo? {
        val format = getSmallestAudio(videoInfo) ?: return null
        val url = format.urlProp

        // Only the SABR URL: its stream tells the head (see SabrLiveHead)
        if (url == null) {
            return getDashInfoSabr(videoInfo, format, detail, probe)
        }

        try {
            return FetchStages.time("headers", detail) { getDashInfoHeaders(url) }
        } catch (ex: FormatUrlRefusedException) {
            return getDashInfoRefused(videoInfo, format, detail, probe)
        } catch (ex: RuntimeException) {
            if (ex !is ArithmeticException && ex !is NumberFormatException && ex !is IllegalStateException) {
                throw ex
            }

            try {
                return FetchStages.time("segment", detail) { getDashInfoUrl(url) }
            } catch (exc: RuntimeException) {
                if (exc !is ArithmeticException && exc !is NumberFormatException) {
                    throw exc
                }

                // Empty results received. Url isn't available or something like that
                return FetchStages.time("segment content", detail) { getDashInfoContent(url) }
            }
        }
    }

    /**
     * The format URLs are refused (see FormatUrlRefusedException): the SABR URL's head, and the answer is played from it alone. Before,
     * the head was asked again (the same 403), the answer was taken for one with nothing to play, and the next client's was fetched
     * (VISIONOS, 3-6 s more to start, a message, and 2 of 4 such streams not started in 15 s).
     *
     * @return null when the SABR URL doesn't tell it either: then as before
     */
    private fun getDashInfoRefused(videoInfo: VideoInfo, audio: AdaptiveVideoFormat, detail: String?, probe: SabrHeadProbe): DashInfo? {
        val info = getDashInfoSabr(videoInfo, audio, detail, probe)

        if (info != null) {
            Log.d(TAG, "Format URLs refused, played from the SABR URL")

            for (format in requireNotNull(videoInfo.adaptiveFormatsProp)) {
                format.clearUrl()
            }
        }

        return info
    }

    /**
     * Each try is a "sabr head" stage, its detail how it ended when it didn't with the head: e.g. "timed out 2500 ms", "HTTP 403", "no
     * head" (3GA34NQZ: a 6.0 s try, and nothing said how it ended). A first try that times out is made again at once, with longer
     * (see SABR_HEAD_FIRST_TRY_MS); once one has timed out, the fetch's own second try isn't made (see getDashInfo).
     *
     * @param detail of the stages: [DASH_INFO_RETRY] for the fetch's second try
     */
    private fun getDashInfoSabr(videoInfo: VideoInfo, audio: AdaptiveVideoFormat, detail: String?, probe: SabrHeadProbe): DashInfo? {
        val source = SabrLiveHead.source ?: return null
        val sabrUrl = videoInfo.serverAbrStreamingUrlProp ?: return null
        val ustreamerConfig = videoInfo.videoPlaybackUstreamerConfigProp ?: return null
        val client = videoInfo.client ?: return null

        val video = getSmallestVideo(videoInfo)
        val host = getHost(sabrUrl)
        val timedOutAgoMs = getSabrHeadTimedOutAgoMs(host)

        // Its server answered neither try a moment ago (see SABR_HEAD_SKIP_MS): without the head, as after they timed out
        if (timedOutAgoMs >= 0) {
            FetchStages.mark("sabr head", "not asked: timed out " + timedOutAgoMs / 1_000 + " s ago")
            probe.isTimedOut = true
            return null
        }

        var i = 0
        while (i < 2 && !Thread.currentThread().isInterrupted) {
            val timeoutMs = if (i == 0) SABR_HEAD_FIRST_TRY_MS else SABR_HEAD_TRY_MS
            val span = FetchStages.begin("sabr head")
            var ending: String? = null

            try {
                val head = source.fetch(
                    sabrUrl,
                    ustreamerConfig,
                    videoInfo.poToken,
                    client,
                    toSabrFormat(audio),
                    if (video != null) toSabrFormat(video) else null,
                    timeoutMs
                )
                Log.d(TAG, String.format("SABR live %s", head))
                ending = if (head != null) null else "no head"

                return if (head != null) DashInfoSabr(head) else null
            } catch (e: InterruptedIOException) {
                // The probe never fails the fetch: without the head, the answer is as before (another client's is fetched)
                Log.e(TAG, String.format("SABR live head timed out after %s ms: %s", timeoutMs, e.message))
                ending = "timed out $timeoutMs ms"
                probe.isTimedOut = true

                // Not a try the fetch's cancel cut short (its thread interrupted, as the loop reads it): the server wasn't waited out
                if (i == 1 && !Thread.currentThread().isInterrupted) {
                    noteSabrHeadTimedOut(host)
                }
            } catch (e: Exception) {
                Log.e(TAG, String.format("SABR live head: %s", e.message))
                ending = e.message ?: e.javaClass.simpleName

                return null
            } finally {
                span.end(
                    if (detail == null) {
                        ending
                    } else if (ending == null) {
                        detail
                    } else {
                        "$detail, $ending"
                    }
                )
            }

            i++
        }

        return null
    }

    private fun toSabrFormat(format: AdaptiveVideoFormat): SabrLiveHead.Format = SabrLiveHead.Format(format.iTagValue, Helpers.parseLong(format.lastModifiedValue), format.xtagsValue, format.bitrateValue)

    private fun getSmallestAudio(videoInfo: VideoInfo): AdaptiveVideoFormat? {
        return videoInfo.adaptiveFormatsProp?.firstOrNull { item -> MediaFormatUtils.isAudio(item.mimeTypeValue) } // smallest format
    }

    private fun getSmallestVideo(videoInfo: VideoInfo): AdaptiveVideoFormat? {
        return videoInfo.adaptiveFormatsProp?.lastOrNull { item -> MediaFormatUtils.isVideo(item.mimeTypeValue) } // smallest format
    }

    private fun getLargestVideo(videoInfo: VideoInfo): AdaptiveVideoFormat? {
        return videoInfo.adaptiveFormatsProp?.firstOrNull { item -> MediaFormatUtils.isVideo(item.mimeTypeValue) } // first is largest
    }
}
