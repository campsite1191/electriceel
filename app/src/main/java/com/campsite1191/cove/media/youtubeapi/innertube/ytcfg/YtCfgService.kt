package com.campsite1191.cove.media.youtubeapi.innertube.ytcfg

import com.campsite1191.cove.media.googlecommon.common.helpers.RetrofitHelper
import com.campsite1191.cove.media.youtubeapi.common.helpers.AppClient
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject

internal object YtCfgService {
    private val api = RetrofitHelper.create(YtCfgApi::class.java)
    private var cachedEncryptedHostFlags: String? = null
    /**
     * The visitor of the embed page the cached encryptedHostFlags are from: they're valid only with it. A /player request whose
     * X-Goog-Visitor-Id is another one is answered "This video is unavailable": WEB_EMBED's was the app's own visitor, and it answered
     * so 8 times of 8 (see VideoInfoService#isRefusal).
     */
    private var cachedEmbedVisitorData: String? = null

    fun getCachedEncryptedHostFlags(videoId: String?): String? {
        return cachedEncryptedHostFlags ?: getEncryptedHostFlags(videoId)
    }

    /**
     * For the X-Goog-Visitor-Id of an embedded client's request (see cachedEmbedVisitorData). Null before the flags are got, or when
     * their page named none.
     */
    @JvmStatic
    fun getCachedEmbedVisitorData(): String? {
        return cachedEmbedVisitorData
    }

    /**
     * Kept, with the visitor of their page (see cachedEmbedVisitorData)
     */
    fun getEncryptedHostFlags(videoId: String?): String? {
        if (videoId == null)
            return null

        val ytCfg = downloadYtCfg(AppClient.WEB_EMBED, videoId)

        return ytCfg.traverse(
            "WEB_PLAYER_CONTEXT_CONFIGS",
            "WEB_PLAYER_CONTEXT_CONFIG_ID_EMBEDDED_PLAYER",
            "encryptedHostFlags"
        )?.asString()?.also {
            cachedEmbedVisitorData =
                ytCfg.traverse("INNERTUBE_CONTEXT", "client", "visitorData")?.let { it as? JsonPrimitive }?.contentOrNull
            cachedEncryptedHostFlags = it
        }
    }

    /**
     * https://github.com/yt-dlp/yt-dlp/blob/48a61d0f38b156785d24df628d42892441e008c4/yt_dlp/extractor/youtube/_base.py#L956
     *
     * https://github.com/yt-dlp/yt-dlp/blob/48a61d0f38b156785d24df628d42892441e008c4/yt_dlp/extractor/youtube/_video.py#L3876
     */
    private fun downloadYtCfg(client: AppClient, videoId: String?): JsonObject? {
        val configUrl = client.getRefererUrl(videoId) ?: return null
        val wrapper = api.getYtCfg(configUrl, client.userAgent)
        val ytCfgStr = RetrofitHelper.get(wrapper)

        // A page without a ytcfg failed the parse with Gson too: it's not an empty config
        return Json.parseToJsonElement(ytCfgStr?.ytCfg!!).jsonObject
    }

    /**
     * The value at the path, or null when a key is missing or a step isn't an object: the same walk as traverseObj
     * (see Utils.kt), for the plain key paths used here, over kotlinx's tree.
     */
    private fun JsonElement?.traverse(vararg path: String): JsonElement? {
        var current = this ?: return null

        for (key in path) {
            current = (current as? JsonObject)?.get(key) ?: return null
        }

        return current
    }

    /**
     * Gson's `asString`: the content of a primitive. A JSON null or a non-primitive failed there too.
     */
    private fun JsonElement.asString(): String = when (this) {
        is JsonNull -> throw UnsupportedOperationException("JsonNull")
        is JsonPrimitive -> content
        else -> throw IllegalStateException("Not a JSON primitive: $this")
    }
}
