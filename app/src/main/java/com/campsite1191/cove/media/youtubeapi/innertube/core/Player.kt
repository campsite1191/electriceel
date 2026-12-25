package com.campsite1191.cove.media.youtubeapi.innertube.core

import android.util.Log
import com.campsite1191.cove.media.googlecommon.common.api.FileApi
import com.campsite1191.cove.media.googlecommon.common.api.FileContent
import com.campsite1191.cove.media.googlecommon.common.helpers.RetrofitHelper
import com.campsite1191.cove.media.youtubeapi.app.AppService
import com.campsite1191.cove.media.youtubeapi.app.PoTokenGate
import com.campsite1191.cove.media.youtubeapi.common.helpers.AppClient
import com.campsite1191.cove.media.youtubeapi.formatbuilders.utils.MediaFormatUtils
import com.campsite1191.cove.media.youtubeapi.innertube.impl.MediaFormatImpl
import com.campsite1191.cove.media.youtubeapi.innertube.impl.MediaItemFormatInfoImpl
import com.campsite1191.cove.media.youtubeapi.innertube.utils.CLIENTS
import com.campsite1191.cove.media.youtubeapi.innertube.utils.DeviceCategory
import com.campsite1191.cove.media.youtubeapi.innertube.utils.URLS
import com.campsite1191.cove.media.youtubeapi.innertube.utils.getRandomUserAgent
import com.campsite1191.cove.media.youtubeapi.innertube.utils.getStringBetweenStrings
import com.campsite1191.cove.media.youtubeapi.service.internal.MediaServiceData
import com.campsite1191.cove.media.youtubeapi.videoinfo.DashInfoApi
import com.campsite1191.cove.media.youtubeapi.videoinfo.FormatUrlRefusedException
import com.campsite1191.cove.media.youtubeapi.videoinfo.SabrLiveHead
import com.campsite1191.cove.media.youtubeapi.videoinfo.models.DashInfo
import com.campsite1191.cove.media.youtubeapi.videoinfo.models.DashInfoContent
import com.campsite1191.cove.media.youtubeapi.videoinfo.models.DashInfoHeaders
import com.campsite1191.cove.media.youtubeapi.videoinfo.models.DashInfoSabr
import com.campsite1191.cove.media.youtubeapi.videoinfo.models.DashInfoUrl
import com.campsite1191.cove.media.youtubeapi.videoinfo.models.VideoUrlHolder
import com.campsite1191.cove.util.helpers.Helpers
import java.io.InterruptedIOException

internal class Player private constructor(
    val playerUrl: String?
) {
    private val tag = Player::class.simpleName

    private val appService by lazy { AppService.instance }
    private val dashInfoApi by lazy { RetrofitHelper.create(DashInfoApi::class.java) }
    private val fileApi by lazy { RetrofitHelper.create(FileApi::class.java) }

    fun getSignatureTimestamp(appClient: AppClient): String? = appService.getSignatureTimestamp(appClient)

    fun decipher(formatInfo: MediaItemFormatInfoImpl) {
        if (formatInfo.isUnplayable) {
            return
        }

        decipherFormats(formatInfo)

        if (formatInfo.isLive) {
            Log.d(tag, "Enable seeking support on live streams...")
            formatInfo.sync(getDashInfo(formatInfo))
        }

        formatInfo.updateVisitorCookie(MediaServiceData.instance.visitorCookie)
        // formatInfo.setClient(getClient())
    }

    // ////////////// DECIPHER //////////////////

    private fun decipherFormats(formatInfo: MediaItemFormatInfoImpl) {
        val adaptiveFormats: List<MediaFormatImpl>? = formatInfo.adaptiveFormats
        val regularFormats: List<MediaFormatImpl>? = formatInfo.urlFormats

        val urlHolders: MutableList<VideoUrlHolder> = mutableListOf()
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
        urlHolders.add(formatInfo.sabrUrlHolder)

        val result: Pair<List<String?>?, List<String?>?>? =
            appService.bulkSigExtract(formatInfo.clientInfo, extractNParams(urlHolders), extractSParams(urlHolders))

        if (result != null) {
            val nParams = result.first
            val signatures = result.second

            applyNParams(urlHolders, nParams)
            applySignatures(urlHolders, signatures)
        }

        applyClientVer(urlHolders)

        val poToken = PoTokenGate.getPoToken(formatInfo.clientInfo, formatInfo.videoId)
        formatInfo.updatePoToken(poToken)
        applySessionPoToken(urlHolders, poToken)
    }

    private fun extractSParams(urlHolders: List<VideoUrlHolder>): List<String?> = urlHolders.map { it.signatureParam }

    private fun extractNParams(urlHolders: List<VideoUrlHolder>): List<String?> = urlHolders.map { it.nParam } // All throttled strings has same values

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

    private fun applyClientVer(urlHolders: List<VideoUrlHolder>) {
        val clientParam = "c"
        val clientVersionParam = "cver"
        for (url in urlHolders) {
            val client = url.getParam(clientParam)
            client?.let {
                when (it) {
                    "WEB" -> url.setParam(clientVersionParam, CLIENTS.WEB.VERSION)
                    "MWEB" -> url.setParam(clientVersionParam, CLIENTS.MWEB.VERSION)
                    "WEB_REMIX" -> url.setParam(clientVersionParam, CLIENTS.YTMUSIC.VERSION)
                    "WEB_KIDS" -> url.setParam(clientVersionParam, CLIENTS.WEB_KIDS.VERSION)
                    "TVHTML5" -> url.setParam(clientVersionParam, CLIENTS.TV.VERSION)
                    "TVHTML5_SIMPLY" -> url.setParam(clientVersionParam, CLIENTS.TV_SIMPLY.VERSION)
                    "TVHTML5_SIMPLY_EMBEDDED_PLAYER" -> url.setParam(clientVersionParam, CLIENTS.TV_EMBEDDED.VERSION)
                    "WEB_EMBEDDED_PLAYER" -> url.setParam(clientVersionParam, CLIENTS.WEB_EMBEDDED.VERSION)
                }
            }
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

    // ////////// DASH INFO ///////////////

    private fun getDashInfo(formatInfo: MediaItemFormatInfoImpl): DashInfo? {
        if (formatInfo.adaptiveFormats.isNullOrEmpty()) {
            return null
        }

        val probe = SabrHeadProbe()
        var info = getCumulativeDashInfo(formatInfo, probe)

        // Do retry. Sometimes the previous try failed? Not after a SABR head that timed out (see VideoInfoServiceBase#getDashInfo).
        if (!probe.isTimedOut &&
            (info == null || info.segmentDurationUsProp <= 0 || info.startTimeMsValue <= 0 || info.startSegmentNumProp < 0)
        ) {
            info = getCumulativeDashInfo(formatInfo, probe)
        }

        return info
    }

    /**
     * Of a fetch's dash info: whether its SABR head probe timed out (see getDashInfoSabr)
     */
    private class SabrHeadProbe {
        var isTimedOut = false
    }

    private fun getCumulativeDashInfo(formatInfo: MediaItemFormatInfoImpl, probe: SabrHeadProbe): DashInfo? {
        val format = getSmallestAudio(formatInfo)

        if (format == null) {
            return null
        }

        // Only the SABR URL: its stream tells the head (see SabrLiveHead)
        if (format.url == null) {
            return getDashInfoSabr(formatInfo, format, probe)
        }

        return try {
            getDashInfoHeaders(format.url)
        } catch (_: FormatUrlRefusedException) {
            // The format URLs are refused: the SABR URL's head (see VideoInfoServiceBase#getDashInfoRefused). Live formats have no range
            // here, so the answer is played from the SABR URL anyway.
            getDashInfoSabr(formatInfo, format, probe)
        } catch (_: Exception) {
            fallbackDashInfo(format)
        }
    }

    private fun getDashInfoSabr(formatInfo: MediaItemFormatInfoImpl, audio: MediaFormatImpl, probe: SabrHeadProbe): DashInfo? {
        val source = SabrLiveHead.source ?: return null
        val sabrUrl = formatInfo.serverAbrStreamingUrl ?: return null
        val ustreamerConfig = formatInfo.videoPlaybackUstreamerConfig ?: return null
        val clientInfo = formatInfo.clientInfo ?: return null

        val video = formatInfo.adaptiveFormats?.lastOrNull { item -> MediaFormatUtils.isVideo(requireNotNull(item).mimeType) } // smallest format

        // A first try that times out is made again at once, with longer (see VideoInfoServiceBase#getDashInfoSabr)
        for (timeoutMs in SABR_HEAD_TRY_TIMEOUTS_MS) {
            try {
                return source.fetch(
                    sabrUrl,
                    ustreamerConfig,
                    formatInfo.poToken,
                    clientInfo,
                    toSabrFormat(audio),
                    video?.let { toSabrFormat(it) },
                    timeoutMs
                )?.let { DashInfoSabr(it) }
            } catch (e: InterruptedIOException) {
                Log.e(tag, "SABR live head timed out after $timeoutMs ms: ${e.message}")
                // Once one has timed out, the fetch's own second try isn't made (see getDashInfo)
                probe.isTimedOut = true
            } catch (e: Exception) {
                Log.e(tag, "SABR live head: ${e.message}")
                return null
            }

            if (Thread.currentThread().isInterrupted) {
                break
            }
        }

        return null
    }

    private fun toSabrFormat(format: MediaFormatImpl) = SabrLiveHead.Format(
        Helpers.parseInt(format.iTag),
        Helpers.parseLong(format.lmt),
        format.xtags,
        Helpers.parseInt(format.bitrate)
    )

    private fun fallbackDashInfo(format: MediaFormatImpl): DashInfo? = try {
        getDashInfoUrl(format.url)
    } catch (_: Exception) {
        // Empty results received. Url isn't available or something like that
        getDashInfoContent(format.url)
    }

    private fun getSmallestAudio(formatInfo: MediaItemFormatInfoImpl): MediaFormatImpl? {
        val format = formatInfo.adaptiveFormats?.firstOrNull { item -> MediaFormatUtils.isAudio(requireNotNull(item).mimeType) } // smallest format
        return format
    }

    private fun getDashInfoUrl(url: String?): DashInfoUrl? {
        if (url == null) {
            return null
        }

        return RetrofitHelper.get(dashInfoApi.getDashInfoUrl(url))
    }

    private fun getDashInfoHeaders(url: String?): DashInfoHeaders? {
        if (url == null) {
            return null
        }

        // Range doesn't work???
        // return RetrofitHelper.getHeaders(mFileApi.getHeaders(url + SMALL_RANGE));
        val response = RetrofitHelper.getResponse(fileApi.getHeaders(url))

        if (response?.code() == 403) {
            throw FormatUrlRefusedException(response.code())
        }

        return DashInfoHeaders(response?.headers())
    }

    private fun getDashInfoContent(url: String?): DashInfoContent? {
        if (url == null) {
            return null
        }

        return RetrofitHelper.get(dashInfoApi.getDashInfoContent(url))
    }

    companion object {
        /**
         * The SABR live head's tries: the first cut sooner (see VideoInfoServiceBase#SABR_HEAD_FIRST_TRY_MS)
         */
        private val SABR_HEAD_TRY_TIMEOUTS_MS = longArrayOf(2_500, 5_000)

        fun create(poToken: String?, playerId: String?): Player {
            val realPLayerId = playerId ?: playerId
            val playerUrl = realPLayerId?.let { getPlayerUrl(it) }
            // val js = getPlayerJs(playerUrl)

            return Player(playerUrl)
        }

        val playerId: String? get() {
            val fileApi = RetrofitHelper.create(FileApi::class.java)
            val js = RetrofitHelper.get(fileApi.getContent("${URLS.YT_BASE}/iframe_api"))

            return getStringBetweenStrings(requireNotNull(requireNotNull(js).content), "player\\/", "\\/")
        }

        fun getPlayerJs(playerUrl: String): FileContent? {
            val fileApi = RetrofitHelper.create(FileApi::class.java)
            return RetrofitHelper.get(fileApi.getContent(mapOf("User-Agent" to getRandomUserAgent(DeviceCategory.DESKTOP)), playerUrl))
        }

        fun getPlayerUrl(playerId: String): String = "${URLS.YT_BASE}/s/player/$playerId/player_ias.vflset/en_US/base.js"
    }
}
