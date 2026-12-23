package com.campsite1191.cove.media.youtubeapi.innertube

import androidx.test.platform.app.InstrumentationRegistry
import com.campsite1191.cove.di.GlobalPreferencesEntryPoint
import com.campsite1191.cove.media.googlecommon.common.helpers.RetrofitHelper
import com.campsite1191.cove.media.youtubeapi.common.helpers.AppClient
import com.campsite1191.cove.media.youtubeapi.innertube.core.HTTPClient
import com.campsite1191.cove.media.youtubeapi.innertube.core.Player
import com.campsite1191.cove.media.youtubeapi.innertube.core.RequestInit
import com.campsite1191.cove.media.youtubeapi.innertube.core.RequestInitBody
import com.campsite1191.cove.media.youtubeapi.innertube.core.Session
import com.campsite1191.cove.media.youtubeapi.innertube.impl.MediaItemFormatInfoImpl
import com.campsite1191.cove.media.youtubeapi.innertube.models.InnertubeContext
import com.campsite1191.cove.media.youtubeapi.innertube.models.PlayerResult
import com.campsite1191.cove.media.youtubeapi.innertube.models.SessionArgs
import com.campsite1191.cove.media.youtubeapi.innertube.utils.getServerAbrStreamingUrl
import com.campsite1191.cove.media.youtubeapi.innertube.utils.getVideoPlaybackUstreamerConfig
import com.campsite1191.cove.media.youtubeapi.innertube.utils.traverseObj
import com.campsite1191.cove.media.youtubeapi.innertube.ytcfg.YtCfgApi
import com.campsite1191.cove.util.prefs.GlobalPreferences
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert
import org.junit.Before
import org.junit.Test

private const val VIDEO_ID = "K04WmBtVsOs"

class InnertubeServiceTest {
    @Before
    fun setUp() {
        GlobalPreferencesEntryPoint.from(InstrumentationRegistry.getInstrumentation().context)
    }

    @Test
    fun testThatSessionDataNotEmpty() {
        val sessionData = Session.getSessionDataResult(SessionArgs())

        Assert.assertNotNull("ytcfg not null", sessionData?.ytcfg?.apiKey)
    }

    @Test
    fun testThatDeviceInfoNotEmpty() {
        val sessionData = Session.getSessionDataResult(SessionArgs())

        Assert.assertNotNull("Device info not null", sessionData?.ytcfg?.deviceInfo)
        Assert.assertNotNull("Has visitor data", sessionData?.ytcfg?.deviceInfo?.visitorData)
        Assert.assertNotNull("App install data not null", sessionData?.ytcfg?.deviceInfo?.appInstallData)
    }

    @Test
    fun testThatInnertubeConfigNotEmpty() {
        val sessionData = Session.getSessionDataResult(SessionArgs())
        Assert.assertNotNull("session data not null", sessionData)
        val deviceInfo = sessionData!!.deviceInfo
        Assert.assertNotNull("session data/device info not null", deviceInfo)

        val options = SessionArgs()
        val context = InnertubeContext(options, deviceInfo!!) // needed later

        val innertubeConfig = Session.retrieveInnertubeConfig(sessionData, context)

        Assert.assertNotNull("innertubeConfig not null", innertubeConfig)
        Assert.assertNotNull("Has coldConfigData", innertubeConfig!!.responseContext?.globalConfigGroup?.rawColdConfigGroup?.configData)
        Assert.assertNotNull("Has coldHashData", innertubeConfig.responseContext?.globalConfigGroup?.coldHashData)
        Assert.assertNotNull("Has hotHashData", innertubeConfig.responseContext?.globalConfigGroup?.hotHashData)
        Assert.assertNotNull("Has configData", innertubeConfig.configData)
    }

    @Test
    fun testCreateProcessedSessionData() {
        val sessionDataProcessed = Session.getSessionData()

        Assert.assertNotNull("context not null", sessionDataProcessed?.context)
        Assert.assertNotNull("Has appInstallData", sessionDataProcessed?.context?.client?.configInfo?.appInstallData)
        Assert.assertNotNull("Has coldConfigData", sessionDataProcessed?.context?.client?.configInfo?.coldConfigData)
        Assert.assertNotNull("Has coldHashData", sessionDataProcessed?.context?.client?.configInfo?.coldHashData)
        Assert.assertNotNull("Has hotHashData", sessionDataProcessed?.context?.client?.configInfo?.hotHashData)
        Assert.assertNotNull("Has configData", sessionDataProcessed?.configData)
    }

    @Test
    fun testGetPlayerId() {
        val playerId = Player.getPlayerId()

        Assert.assertNotNull("playerId not null", playerId)
    }

    @Test
    fun testGetPlayerJs() {
        val playerId = Player.getPlayerId()
        val playerUrl = Player.getPlayerUrl(playerId!!)

        val js = Player.getPlayerJs(playerUrl)

        Assert.assertNotNull("js not null", js)
    }

    @Test
    fun testGetVideoResults() {
        val session = Session.create()
        val playerResult = getPlayerResult(session!!)

        Assert.assertNotNull("Player result not null", playerResult!!)
        Assert.assertNotNull("Player has server abr url", playerResult.getServerAbrStreamingUrl())
        Assert.assertNotNull("Player has server streaming config", playerResult.getVideoPlaybackUstreamerConfig())
    }

    @Test
    fun testDecipherVideoResults() {
        val session = Session.create()
        val playerResult = getPlayerResult(session!!)

        val formatInfo = MediaItemFormatInfoImpl(playerResult!!)

        val sabrUrl = formatInfo.serverAbrStreamingUrl

        Assert.assertNotNull("sabrUrl not null", sabrUrl)

        session.player.decipher(formatInfo)

        val sabrUrl2 = formatInfo.serverAbrStreamingUrl

        Assert.assertNotNull("sabrUrl2 not null", sabrUrl2)

        Assert.assertNotEquals("sabr urls not equals", sabrUrl, sabrUrl2)
    }

    @Test
    fun testEmbedYtCfg() {
        val api = RetrofitHelper.create(YtCfgApi::class.java)
        val client = AppClient.WEB_EMBED
        val wrapper = api.getYtCfg(client.getRefererUrl("6sJZNpPgys4")!!, client.userAgent)

        val ytCfgStr = RetrofitHelper.get(wrapper)

        Assert.assertNotNull("ytytCfg not null", ytCfgStr?.ytCfg)

        val root = Json.parseToJsonElement(ytCfgStr?.ytCfg!!)

        val encryptedHostFlags = traverseObj(
            root,
            "WEB_PLAYER_CONTEXT_CONFIGS",
            "WEB_PLAYER_CONTEXT_CONFIG_ID_EMBEDDED_PLAYER",
            "encryptedHostFlags"
        )?.jsonPrimitive?.content

        Assert.assertNotNull("encryptedHostFlags not null", encryptedHostFlags)
    }

    @Test
    fun testThatFormatInfoV2() {
        val formatInfo = InnertubeService.createFormatInfoV2(VIDEO_ID)

        Assert.assertNotNull("formatInfo v2 not empty", formatInfo)
    }

    private fun getPlayerResult(session: Session): PlayerResult? {
        val httpClient = HTTPClient(session)

        return httpClient.fetch("/player", RequestInit(body = RequestInitBody(VIDEO_ID, session = session)))
    }
}
