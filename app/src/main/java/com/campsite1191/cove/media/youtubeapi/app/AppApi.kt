package com.campsite1191.cove.media.youtubeapi.app

import com.campsite1191.cove.media.googlecommon.common.converters.regexp.WithRegExp
import com.campsite1191.cove.media.youtubeapi.app.models.AppInfo
import com.campsite1191.cove.media.youtubeapi.app.models.ClientData
import com.campsite1191.cove.media.youtubeapi.app.models.PlayerData
import com.campsite1191.cove.media.youtubeapi.app.models.TvConfig
import retrofit2.Call
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.Url

@WithRegExp
interface AppApi {
    /**
     * Get player version that associated with specified user agent.<br></br>
     * Note, that user agent should be obtained from the Smart TV device.<br></br>
     * Player url example: <b>"player_url":"\/s\/player\/e49bfb00\/tv-player-ias.vflset\/tv-player-ias.js"</b><br></br>
     * Lang change tv's url: https://www.youtube.com/tv?hrld=1
     */
    @GET("https://www.youtube.com/tv")
    fun getAppInfo(@Header("User-Agent") userAgent: String?): Call<AppInfo>

    /**
     * Get player version that associated with specified user agent.<br></br>
     * Note, that user agent should be obtained from the Smart TV device.<br></br>
     * Note, 'visitorInfoLive' is used to obtain right 'googleVisitorId' (preserves anonymous history trace).<br></br>
     * Player url example: <b>"player_url":"\/s\/player\/e49bfb00\/tv-player-ias.vflset\/tv-player-ias.js"</b><br></br>
     * Lang change tv's url: https://www.youtube.com/tv?hrld=1
     */
    @GET("https://www.youtube.com/tv")
    fun getAppInfo(@Header("User-Agent") userAgent: String?, @Header("Cookie") visitorInfoLive: String?): Call<AppInfo>

    /**
     * Returns useful player data such as Decipher function and Client Playback Nonce (CPN) constant
     */
    @GET
    fun getPlayerData(@Url playerUrl: String?): Call<PlayerData>

    /**
     * Same endpoint the official TV app queries on startup.
     */
    @GET("https://www.youtube.com/tv_config?action_get_config=true&client=lb4&theme=cl")
    fun getTvConfig(): Call<TvConfig>

    /**
     * Contains constants used in Auth<br></br>
     * Such as client_secret and client_id<br></br>
     * Located inside base.js (modern clients) or main.js (Cobalt/Legacy)
     */
    @GET
    fun getClientData(@Url clientUrl: String?): Call<ClientData>
}
