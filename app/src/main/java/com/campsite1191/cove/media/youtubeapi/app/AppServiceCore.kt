package com.campsite1191.cove.media.youtubeapi.app

import com.campsite1191.cove.media.googlecommon.common.helpers.DefaultHeaders
import com.campsite1191.cove.media.googlecommon.common.helpers.RetrofitHelper
import com.campsite1191.cove.media.youtubeapi.app.models.AppInfo
import com.campsite1191.cove.media.youtubeapi.app.models.ClientData
import com.campsite1191.cove.media.youtubeapi.app.models.TvConfig
import com.campsite1191.cove.media.youtubeapi.app.playerdata.PlayerDataExtractor
import com.campsite1191.cove.media.youtubeapi.app.playerdata.TclPlayerDataExtractor
import com.campsite1191.cove.media.youtubeapi.app.playerdata.WebPlayerDataExtractor
import com.campsite1191.cove.media.youtubeapi.common.helpers.AppClient
import com.campsite1191.cove.media.youtubeapi.service.internal.MediaServiceData
import retrofit2.Call
import retrofit2.Response

internal open class AppServiceCore {
    private val appApi: AppApi = RetrofitHelper.create(AppApi::class.java)

    /**
     * Obtains info with respect of anonymous browsing data (visitor cookie)
     */
    open fun getAppInfo(userAgent: String?): AppInfo? {
        val visitorCookie = dataProp.visitorCookie
        val wrapper: Call<AppInfo> = appApi.getAppInfo(userAgent, visitorCookie)
        var result: AppInfo? = null

        val response: Response<AppInfo>? = RetrofitHelper.getResponse(wrapper)

        if (response != null) {
            // val visitorInfoCookie = RetrofitHelper.getCookie(response, AppConstants.VISITOR_INFO_COOKIE)
            // val visitorPrivacyCookie = RetrofitHelper.getCookie(response, AppConstants.VISITOR_PRIVACY_COOKIE)
            // getData().setVisitorCookie(Helpers.join("; ", visitorInfoCookie, visitorPrivacyCookie))
            dataProp.updateVisitorCookie(RetrofitHelper.getCookies(response))
            result = response.body()
        }

        return result
    }

    open fun getPlayerDataExtractor(playerUrl: String?): PlayerDataExtractor? = getPlayerDataExtractor(null, playerUrl)

    open fun getPlayerDataExtractor(client: AppClient?): PlayerDataExtractor = getPlayerDataExtractor(client, playerUrlProp)

    open fun getPlayerDataExtractor(client: AppClient?, playerUrl: String?): PlayerDataExtractor {
        // Only the TCL flavored player (e.g. resolved from tv_config) has a different n-function shape.
        // Other urls (e.g. fallbacks) are regular players and should be solved the regular way, whatever the client is.
        return if (isTcl(client)) TclPlayerDataExtractor(requireNotNull(playerUrl)) else WebPlayerDataExtractor(requireNotNull(playerUrl))
    }

    val tvConfig: TvConfig? get() {
        val wrapper: Call<TvConfig> = appApi.tvConfig()
        return RetrofitHelper.get(wrapper)
    }

    protected open fun isTcl(client: AppClient?): Boolean = client != null && client.isTVClient && client != AppClient.TV_DOWNGRADED

    protected open fun getClientData(clientUrl: String?): ClientData? {
        if (clientUrl == null) {
            return null
        }

        val wrapper: Call<ClientData> = appApi.getClientData(clientUrl)
        var clientData: ClientData? = RetrofitHelper.get(wrapper)

        // Seems that legacy script encountered.
        if (clientData == null) {
            clientData = RetrofitHelper.get(appApi.getClientData(getLegacyClientUrl(clientUrl)))
        }

        return clientData
    }

    fun invalidateVisitorData() {
        dataProp.updateVisitorCookie(null)
    }

    open fun invalidateCache() {
        // NOP
    }

    open fun isPlayerCacheActual(): Boolean {
        // NOP
        return false
    }

    /**
     * The client's player data is ready for its first extraction (see PlayerDataExtractor#warmUp)
     */
    open fun isPlayerDataWarm(client: AppClient?): Boolean {
        // NOP: the data is made again for each extraction
        return true
    }

    /**
     * The app info is due its refresh soon, or past it: the next fetch would get it again, and load the player of a new url
     */
    open fun isPlayerDataToRefresh(): Boolean {
        // NOP: nothing is kept
        return false
    }

    /**
     * Gets the app info again before it's due, and loads the player of its url (see isPlayerDataToRefresh)
     */
    open fun refreshPlayerData(client: AppClient?) {
        // NOP: nothing is kept
    }

    /**
     * Before the refresh, while fetches run (see refreshPlayerData)
     */
    open fun preparePlayerDataRefresh(client: AppClient?) {
        // NOP: nothing is kept
    }

    // Moved from AppService

    val clientId: String? get() {
        val clientData = clientDataProp
        return clientData?.clientId
    }

    /**
     * Constant used in AuthApi
     */
    val clientSecret: String? get() {
        val clientData = clientDataProp
        return clientData?.clientSecret
    }

    /**
     * Used with get_video_info, anonymous search and suggestions
     */
    val visitorDataProp: String? get() {
        val appInfoData = appInfoDataValue
        return appInfoData?.visitorDataProp
    }

    val playerUrlProp: String? get() {
        val appInfoData = appInfoDataValue
        return appInfoData?.playerUrlProp
    }

    val clientUrlProp: String? get() {
        val appInfoData = appInfoDataValue
        return appInfoData?.clientUrlProp
    }

    private val appInfoDataValue: AppInfo? get() = getAppInfo(DefaultHeaders.APP_USER_AGENT)

    private val clientDataProp: ClientData? get() = getClientData(clientUrlProp)

    val playerDataExtractor: PlayerDataExtractor? get() = getPlayerDataExtractor(playerUrlProp)

    open fun refreshCacheIfNeeded() {
        appInfoDataValue
        clientDataProp
        playerDataExtractor
    }

    protected val dataProp: MediaServiceData get() = MediaServiceData.instance

    companion object {
        private fun getLegacyClientUrl(clientUrl: String?): String? {
            if (clientUrl == null) {
                return null
            }

            return clientUrl
                .replace("/dg=0/", "/exm=base/ed=1/")
                .replace("/m=base", "/m=main")
        }
    }
}
