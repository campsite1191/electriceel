package com.campsite1191.cove.smartyoutubetv2.common.exoplayer.other

import android.os.SystemClock
import android.util.Log
import com.campsite1191.cove.media.googlecommon.common.helpers.DefaultHeaders
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaItemFormatInfo
import com.campsite1191.cove.sharedutils.okhttp.OkHttpManager
import com.campsite1191.cove.smartyoutubetv2.sabr.SabrLiveHeadProtocol
import com.campsite1191.cove.smartyoutubetv2.sabr.parser.misc.Utils
import com.campsite1191.cove.media.youtubeapi.videoinfo.SabrLiveHead
import java.io.IOException
import java.io.InterruptedIOException
import java.util.concurrent.TimeUnit
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

/**
 * A live stream's head over SABR, for one whose formats have no URLs (see SabrLiveHead, SabrLiveHeadProtocol): on the app's OkHttp
 * client (its DNS and IPv6 settings), the connection closed once the live metadata is read
 */
object SabrLiveHeadFetcher : SabrLiveHead.Source {
    private const val TAG = "SabrLiveHeadFetcher"
    private val PROTOBUF = "application/x-protobuf".toMediaType()
    private const val MAX_REDIRECTS = 2

    @JvmStatic
    fun install() {
        SabrLiveHead.setSource(this)
    }

    override fun fetch(
        serverAbrStreamingUrl: String?,
        videoPlaybackUstreamerConfig: String?,
        poToken: String?,
        clientInfo: MediaItemFormatInfo.ClientInfo,
        audio: SabrLiveHead.Format,
        video: SabrLiveHead.Format?,
        timeoutMs: Long
    ): SabrLiveHead? {
        val body = SabrLiveHeadProtocol.createRequestBody(checkNotNull(videoPlaybackUstreamerConfig), poToken, clientInfo, audio, video)
        // The redirects within the same time: each request gets what's left of it
        val deadlineMs = SystemClock.elapsedRealtime() + timeoutMs
        var url = serverAbrStreamingUrl ?: throw IOException("No streaming URL")

        for (i in 0..MAX_REDIRECTS) {
            val leftMs = deadlineMs - SystemClock.elapsedRealtime()

            if (leftMs <= 0) {
                throw InterruptedIOException("timeout, after $i redirects")
            }

            val client = OkHttpManager.instance().client.newBuilder()
                .callTimeout(leftMs, TimeUnit.MILLISECONDS)
                .build()
            val request = Request.Builder()
                .url(Utils.updateQuery(url, "rn", 0) ?: url)
                .header("User-Agent", DefaultHeaders.APP_USER_AGENT)
                .header("Accept", "application/vnd.yt-ump")
                .post(body.toRequestBody(PROTOBUF))
                .build()

            client.newCall(request).execute().use { response ->
                val responseBody = response.body

                if (!response.isSuccessful || responseBody == null) {
                    Log.e(TAG, String.format("Response %s", response.code))
                    throw IOException("HTTP " + response.code)
                }

                val result = SabrLiveHeadProtocol.readResponse(responseBody.byteStream())

                if (result.head != null || result.redirectUrl == null) {
                    return result.head
                }

                url = result.redirectUrl ?: url
            }
        }

        throw IOException("redirected " + (MAX_REDIRECTS + 1) + " times")
    }
}
