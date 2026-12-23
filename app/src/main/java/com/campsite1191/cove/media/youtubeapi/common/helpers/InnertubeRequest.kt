package com.campsite1191.cove.media.youtubeapi.common.helpers

import com.campsite1191.cove.media.googlecommon.common.locale.LocaleManager
import com.campsite1191.cove.media.youtubeapi.app.AppService
import kotlinx.serialization.Serializable

/**
 * A request to an Innertube endpoint. Every endpoint shares the client context; the optional fields
 * are the request-specific parameters. Null fields are left out of the JSON by [com.campsite1191.cove.media.googlecommon.common.converters.json.APP_JSON].
 */
@Serializable
data class InnertubeRequest(
    val context: InnertubeContext,
    val racyCheckOk: Boolean? = null,
    val contentCheckOk: Boolean? = null,
    val target: InnertubeActionTarget? = null,
    val channelIds: List<String>? = null,
    val params: String? = null,
    val nop: String? = null,
    val accountReadMask: InnertubeAccountReadMask? = null,
    val feedbackTokens: List<String>? = null,
    val actions: List<InnertubeAction>? = null,
    val playlistId: String? = null,
    val playlistIndex: Int? = null,
    val videoIds: List<String>? = null,
    val title: String? = null,
    val privacyStatus: String? = null,
    val continuation: String? = null,
    val browseId: String? = null,
    val videoId: String? = null,
    val query: String? = null,
    val notificationsMenuRequestType: String? = null,
    val serializedRecordNotificationInteractionsRequest: String? = null,
    val disablePlayerResponse: Boolean? = null,
    val inputType: String? = null,
    val sequenceParams: String? = null,
    val panelId: String? = null,
    val cpn: String? = null,
    val playerRequest: InnertubePlayerRequest? = null,
    val playbackContext: InnertubePlaybackContext? = null,
    val serviceIntegrityDimensions: InnertubeServiceIntegrityDimensions? = null
)

@Serializable
data class InnertubeContext(
    val client: InnertubeClient,
    val clickTracking: InnertubeClickTracking? = null,
    val user: InnertubeUser? = null,
    val thirdParty: InnertubeThirdParty? = null
)

@Serializable
data class InnertubeClient(
    val clientName: String,
    val clientVersion: String,
    val clientScreen: String,
    val userAgent: String,
    val browserName: String? = null,
    val browserVersion: String? = null,
    val androidSdkVersion: String? = null,
    val osName: String? = null,
    val osVersion: String? = null,
    val deviceModel: String? = null,
    val deviceMake: String? = null,
    val tvAppInfo: InnertubeTvAppInfo? = null,
    val webpSupport: Boolean? = null,
    val animatedWebpSupport: Boolean? = null,
    val acceptLanguage: String,
    val acceptRegion: String,
    val utcOffsetMinutes: String,
    val visitorData: String? = null
)

@Serializable
data class InnertubeClientDetails(
    val androidSdkVersion: String? = null,
    val osName: String? = null,
    val osVersion: String? = null,
    val deviceModel: String? = null,
    val deviceMake: String? = null
)

@Serializable
data class InnertubeBrowseDetails(
    val tvAppInfo: InnertubeTvAppInfo? = null,
    val webpSupport: Boolean? = null,
    val animatedWebpSupport: Boolean? = null
)

@Serializable
data class InnertubeTvAppInfo(
    val appQuality: String? = null,
    val zylonLeftNav: Boolean? = null,
    val livingRoomPoTokenId: String? = null
)

@Serializable
data class InnertubeUser(
    val enableSafetyMode: Boolean,
    val lockedSafetyMode: Boolean
)

@Serializable
data class InnertubeClickTracking(
    val clickTrackingParams: String
)

@Serializable
data class InnertubeThirdParty(
    val embedUrl: String
)

@Serializable
data class InnertubePlayerRequest(
    val racyCheckOk: Boolean? = null,
    val contentCheckOk: Boolean? = null,
    val videoId: String? = null,
    val cpn: String? = null
)

@Serializable
data class InnertubeServiceIntegrityDimensions(
    val poToken: String
)

@Serializable
data class InnertubePlaybackContext(
    val contentPlaybackContext: InnertubeContentPlaybackContext,
    val devicePlaybackCapabilities: InnertubeDevicePlaybackCapabilities,
    val reloadPlaybackContext: InnertubeReloadPlaybackContext? = null
)

@Serializable
data class InnertubeContentPlaybackContext(
    val html5Preference: String,
    val lactMilliseconds: Int,
    val isInlinePlaybackNoAd: Boolean,
    val signatureTimestamp: Int? = null,
    val encryptedHostFlags: String? = null
)

@Serializable
data class InnertubeDevicePlaybackCapabilities(
    val supportsVp9Encoding: Boolean,
    val supportXhr: Boolean
)

@Serializable
data class InnertubeReloadPlaybackContext(
    val reloadPlaybackParams: InnertubeReloadPlaybackParams
)

@Serializable
data class InnertubeReloadPlaybackParams(
    val token: String
)

@Serializable
data class InnertubeActionTarget(
    val videoId: String? = null,
    val playlistId: String? = null
)

@Serializable
data class InnertubeAccountReadMask(
    val returnOwner: Boolean? = null,
    val returnBrandAccounts: Boolean? = null,
    val returnPersonaAccounts: Boolean? = null
)

@Serializable
data class InnertubeAction(
    val addedVideoId: String? = null,
    val removedVideoId: String? = null,
    val playlistVideoOrder: String? = null,
    val playlistName: String? = null,
    val action: String? = null
)

/**
 * Builds the common Innertube context and the request parameters. Use [innertubeRequest] for the
 * client variants.
 */
internal class InnertubeRequestBuilder(
    private val client: AppClient,
    private val includeBrowseDetails: Boolean = true,
    private val language: String? = null,
    private val country: String? = null
) {
    var racyCheckOk: Boolean? = true
    var contentCheckOk: Boolean? = true
    var target: InnertubeActionTarget? = null
    var channelIds: List<String>? = null
    var params: String? = null
    var nop: String? = null
    var accountReadMask: InnertubeAccountReadMask? = null
    var feedbackTokens: List<String>? = null
    var actions: List<InnertubeAction>? = null
    var playlistId: String? = null
    var playlistIndex: Int? = null
    var videoIds: List<String>? = null
    var title: String? = null
    var privacyStatus: String? = null
    var continuation: String? = null
    var browseId: String? = null
    var videoId: String? = null
    var query: String? = null
    var notificationsMenuRequestType: String? = null
    var serializedRecordNotificationInteractionsRequest: String? = null
    var disablePlayerResponse: Boolean? = null
    var inputType: String? = null
    var sequenceParams: String? = null
    var panelId: String? = null
    var cpn: String? = null
    var playerRequest: InnertubePlayerRequest? = null
    var playbackContext: InnertubePlaybackContext? = null
    var serviceIntegrityDimensions: InnertubeServiceIntegrityDimensions? = null

    var clickTrackingParams: String? = null
    var includeEmbeddedThirdParty: Boolean = false
    var tvAppInfo: InnertubeTvAppInfo? = null
    var visitorData: String? = null
    var includeDefaultVisitorData: Boolean = true
    var utcOffsetMinutes: Int? = null

    fun build(): InnertubeRequest {
        val localeManager = LocaleManager.instance()
        val acceptLanguage = requireNotNull(language ?: localeManager.getLanguage())
        val acceptRegion = requireNotNull(country ?: localeManager.getCountry())
        val offset = utcOffsetMinutes ?: localeManager.getUtcOffsetMinutes()
        val clientDetails = client.clientDetails
        val browseDetails = if (includeBrowseDetails) client.browseDetails else null

        val clientData = InnertubeClient(
            clientName = client.clientName,
            clientVersion = client.clientVersion,
            clientScreen = client.clientScreen,
            userAgent = client.userAgent,
            browserName = client.browserName,
            browserVersion = client.browserVersion,
            androidSdkVersion = clientDetails?.androidSdkVersion,
            osName = clientDetails?.osName,
            osVersion = clientDetails?.osVersion,
            deviceModel = clientDetails?.deviceModel,
            deviceMake = clientDetails?.deviceMake,
            tvAppInfo = tvAppInfo ?: browseDetails?.tvAppInfo,
            webpSupport = browseDetails?.webpSupport,
            animatedWebpSupport = browseDetails?.animatedWebpSupport,
            acceptLanguage = acceptLanguage,
            acceptRegion = acceptRegion,
            utcOffsetMinutes = offset.toString(),
            visitorData = if (includeDefaultVisitorData) visitorData ?: AppService.instance().getVisitorData() else visitorData
        )

        val context = InnertubeContext(
            client = clientData,
            clickTracking = clickTrackingParams?.let { InnertubeClickTracking(it) },
            user = InnertubeUser(enableSafetyMode = false, lockedSafetyMode = false),
            thirdParty = if (includeEmbeddedThirdParty && client.isEmbedded) InnertubeThirdParty("https://www.reddit.com/") else null
        )

        return InnertubeRequest(
            context = context,
            racyCheckOk = racyCheckOk,
            contentCheckOk = contentCheckOk,
            target = target,
            channelIds = channelIds,
            params = params,
            nop = nop,
            accountReadMask = accountReadMask,
            feedbackTokens = feedbackTokens,
            actions = actions,
            playlistId = playlistId,
            playlistIndex = playlistIndex,
            videoIds = videoIds,
            title = title,
            privacyStatus = privacyStatus,
            continuation = continuation,
            browseId = browseId,
            videoId = videoId,
            query = query,
            notificationsMenuRequestType = notificationsMenuRequestType,
            serializedRecordNotificationInteractionsRequest = serializedRecordNotificationInteractionsRequest,
            disablePlayerResponse = disablePlayerResponse,
            inputType = inputType,
            sequenceParams = sequenceParams,
            panelId = panelId,
            cpn = cpn,
            playerRequest = playerRequest,
            playbackContext = playbackContext,
            serviceIntegrityDimensions = serviceIntegrityDimensions
        )
    }
}

internal fun innertubeRequest(
    client: AppClient,
    includeBrowseDetails: Boolean = true,
    language: String? = null,
    country: String? = null,
    block: InnertubeRequestBuilder.() -> Unit
): InnertubeRequest = InnertubeRequestBuilder(client, includeBrowseDetails, language, country).apply(block).build()
