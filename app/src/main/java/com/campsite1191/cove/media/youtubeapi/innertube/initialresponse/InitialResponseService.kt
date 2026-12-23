package com.campsite1191.cove.media.youtubeapi.innertube.initialresponse

import com.campsite1191.cove.media.googlecommon.common.converters.json.APP_JSON
import com.campsite1191.cove.media.googlecommon.common.helpers.RetrofitOkHttpHelper
import com.campsite1191.cove.media.googlecommon.common.js.JSInterpret
import com.campsite1191.cove.media.youtubeapi.common.helpers.AppClient
import com.campsite1191.cove.media.youtubeapi.innertube.models.PlayerResult
import com.campsite1191.cove.media.youtubeapi.videoinfo.models.VideoInfo
import com.campsite1191.cove.util.okhttp.OkHttpManager
import java.util.regex.Pattern
import kotlinx.serialization.SerializationException
import kotlinx.serialization.decodeFromString

internal object InitialResponseService {
    private val YT_INITIAL_PLAYER_RESPONSE_RE: Pattern = Pattern.compile("""ytInitialPlayerResponse\s*=""")

    @JvmStatic
    fun getVideoInfo(videoId: String, auth: Boolean = false): VideoInfo? {
        val response = getPlayerResponse(videoId, auth) ?: return null
        return try {
            APP_JSON.decodeFromString<VideoInfo>(response)
        } catch (_: SerializationException) {
            null
        }
    }

    fun getPlayerResult(videoId: String, auth: Boolean = false): PlayerResult? {
        getPlayerResponse(videoId, auth)?.let {
            return try {
                APP_JSON.decodeFromString<PlayerResult>(it)
            } catch (_: SerializationException) {
                null
            }
        }

        return null
    }

    private fun getPlayerResponse(videoId: String, auth: Boolean = false): String? {
        val result = makeRequest("https://www.youtube.com/watch?v=$videoId&bpctr=9999999999&has_verified=1", auth)

        return result?.let {
            JSInterpret.searchJson(YT_INITIAL_PLAYER_RESPONSE_RE, it)
        }
    }

    private fun makeRequest(
        url: String,
        auth: Boolean
    ): String? {
        val response = OkHttpManager.instance().doGetRequest(
            url,
            if (auth) RetrofitOkHttpHelper.authHeaders else null
        )

        return if (response.isSuccessful) response.body?.string() else null
    }
}
