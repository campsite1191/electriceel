package com.campsite1191.cove.media.youtubeapi.common.helpers

import com.campsite1191.cove.media.googlecommon.common.locale.LocaleManager
import com.campsite1191.cove.media.youtubeapi.app.AppService
import com.campsite1191.cove.media.youtubeapi.innertube.ytcfg.YtCfgService
import com.campsite1191.cove.util.helpers.Helpers

internal enum class PostDataType { Player, Browse }

// Use protobuf to bypass geo-blocking
private const val GEO_PARAMS: String = "CgIQBg%3D%3D"

internal class QueryBuilder(private val client: AppClient) {
    private val localeManager by lazy { LocaleManager.instance }
    private val appService by lazy { AppService.instance }
    private var type: PostDataType = PostDataType.Player
    private var acceptLanguage: String? = null
    private var acceptRegion: String? = null
    private var utcOffsetMinutes: Int? = null
    private var visitorData: String? = null
    private var cpn: String? = null
    private var browseId: String? = null
    private var continuationId: String? = null
    private var videoId: String? = null
    private var playlistId: String? = null
    private var playlistIndex: Int? = null
    private var clickTrackingParams: String? = null
    private var panelId: String? = null
    private var params: String? = null
    private var poToken: String? = null
    private var livingRoomPoTokenId: String? = null
    private var reloadPlaybackToken: String? = null
    private var signatureTimestamp: Int? = null
    private var isGeoFixEnabled: Boolean = false

    fun updateType(type: PostDataType) = apply { this.type = type }
    fun updateLanguage(lang: String?) = apply { acceptLanguage = lang }
    fun updateCountry(country: String?) = apply { acceptRegion = country }
    fun updateUtcOffsetMinutes(offset: Int?) = apply { utcOffsetMinutes = offset }
    fun updateBrowseId(browseId: String?) = apply { this.browseId = browseId }
    fun updateContinuationId(continuationId: String?) = apply { this.continuationId = continuationId }
    fun updateVideoId(videoId: String?) = apply { this.videoId = videoId }
    fun updatePlaylistId(playlistId: String?) = apply { this.playlistId = playlistId }
    fun updatePlaylistIndex(playlistIndex: Int?) = apply { this.playlistIndex = playlistIndex }
    fun updatePoToken(poToken: String?) = apply { this.poToken = poToken }
    fun updateLivingRoomPoTokenId(poTokenId: String?) = apply { livingRoomPoTokenId = poTokenId }
    fun updateReloadPlaybackToken(token: String?) = apply { reloadPlaybackToken = token }
    fun updateClientPlaybackNonce(cpn: String?) = apply { this.cpn = cpn }
    fun updateSignatureTimestamp(timestamp: Int?) = apply { signatureTimestamp = timestamp }
    fun updateClickTrackingParams(params: String?) = apply { clickTrackingParams = params }
    fun updatePanelId(panelId: String?) = apply { this.panelId = panelId }
    fun updateParams(params: String?) = apply { this.params = params }
    fun updateVisitorData(visitorData: String?) = apply { this.visitorData = visitorData }
    fun enableGeoFix(enableGeoFix: Boolean) = apply { isGeoFixEnabled = enableGeoFix }

    fun build(): InnertubeRequest {
        // TODO: need more robust type detection
        if (browseId != null || continuationId != null || params != null) {
            type = PostDataType.Browse
        }

        if (acceptLanguage == null) {
            acceptLanguage = localeManager.language
        }

        if (acceptRegion == null) {
            acceptRegion = localeManager.country
        }

        if (utcOffsetMinutes == null) {
            utcOffsetMinutes = localeManager.utcOffsetMinutes
        }

        if (playerDataCheck() || browseDataCheck()) {
            if (visitorData == null) {
                visitorData = appService.visitorDataProp
            }
        }

        if (playerDataCheck()) {
            if (cpn == null) {
                cpn = appService.getClientPlaybackNonce(client) // get it somewhere else?
            }

            // Newer TV -tcl player variants use 8 digits timestamp, usually with 001 suffix, and dedicated nParam/nSig generation.
            // E.g. web: 20522 vs tv: 20522001
            // NOTE: wrong timestamp format yield 'page should be reloaded' error (this happens on the TV variant at least)
            // if (signatureTimestamp == null || signatureTimestamp == -1)
            //    signatureTimestamp = Helpers.parseInt(appService.signatureTimestamp?.let {
            //        if (client.isTVClient && it.length == 5) it + "001" else it
            //    }) // get it somewhere else?
            // NOTE: downgraded UAs use the same timestamp format for WEB and TV
            if (signatureTimestamp == null || signatureTimestamp == -1) {
                signatureTimestamp = Helpers.parseInt(appService.getSignatureTimestamp(client)) // get it somewhere else?
            }
        }

        val builder = InnertubeRequestBuilder(
            client,
            includeBrowseDetails = browseDataCheck(),
            language = acceptLanguage,
            country = acceptRegion
        )
        builder.utcOffsetMinutes = utcOffsetMinutes
        builder.visitorData = visitorData
        builder.includeDefaultVisitorData = false
        builder.clickTrackingParams = clickTrackingParams
        builder.includeEmbeddedThirdParty = true
        if (type == PostDataType.Player) {
            builder.tvAppInfo = livingRoomPoTokenId?.let { InnertubeTvAppInfo(livingRoomPoTokenId = it) }
        }

        builder.browseId = browseId
        builder.continuation = continuationId
        builder.playlistId = playlistId
        builder.playlistIndex = playlistId?.let { playlistIndex?.coerceAtLeast(0) ?: 0 }
        builder.panelId = panelId
        builder.params = if (isGeoFixEnabled) GEO_PARAMS else params ?: client.params
        builder.serviceIntegrityDimensions = poToken?.let { InnertubeServiceIntegrityDimensions(it) }
        builder.playbackContext = createPlaybackContext()

        if (client.isReelClient) {
            builder.racyCheckOk = null
            builder.contentCheckOk = null
            builder.playerRequest = InnertubePlayerRequest(
                racyCheckOk = true,
                contentCheckOk = true,
                videoId = videoId,
                cpn = cpn
            )
        } else {
            builder.racyCheckOk = true
            builder.contentCheckOk = true
            builder.videoId = videoId
            builder.cpn = cpn
        }

        return builder.build()
    }

    /**
     * isInlinePlaybackNoAd https://iter.ca/post/yt-adblock/
     * According to someone in the YouTube.js Discord server, setting supportXhr to false brings the URLs back for TV (matrix chat)
     * use_ad_playback_context`: Skip preroll ads to eliminate the mandatory wait period before download.
     * Do NOT use this when passing premium account cookies to yt-dlp, as it will result in a loss of premium formats.
     * Only effective with the `web`, `web_safari`, `web_music` and `mweb` player clients. Either `true` or `false`
     * use_ad_playback_context extractor-arg: https://github.com/yt-dlp/yt-dlp/commit/f7acf3c1f42cc474927ecc452205d7877af36731
     */
    private fun createPlaybackContext(): InnertubePlaybackContext? = signatureTimestamp?.let {
        // web_embedded player requests may need encryptedHostFlags in its contentPlaybackContext.
        // This can be detected with the embeds_enable_encrypted_host_flags_enforcement experiment flag,
        // but there is no harm in including encryptedHostFlags with all web_embedded player requests.
        val encryptedHostFlags = if (client.isEmbedded) YtCfgService.getCachedEncryptedHostFlags(videoId) else null
        // Token from SABR ReloadPlayerResponse (reload_playback_params).
        // Without it the SABR server keeps answering with ReloadPlayerResponse and no media.
        val reloadPlaybackContext = reloadPlaybackToken?.let {
            InnertubeReloadPlaybackContext(InnertubeReloadPlaybackParams(it))
        }
        InnertubePlaybackContext(
            contentPlaybackContext = InnertubeContentPlaybackContext(
                html5Preference = "HTML5_PREF_WANTS",
                lactMilliseconds = 60000,
                isInlinePlaybackNoAd = true,
                signatureTimestamp = it,
                encryptedHostFlags = encryptedHostFlags
            ),
            devicePlaybackCapabilities = InnertubeDevicePlaybackCapabilities(
                supportsVp9Encoding = true,
                supportXhr = !client.isTVClient
            ),
            reloadPlaybackContext = reloadPlaybackContext
        )
    }

    private fun playerDataCheck() = videoId != null && type == PostDataType.Player
    private fun browseDataCheck() = type == PostDataType.Browse
}
