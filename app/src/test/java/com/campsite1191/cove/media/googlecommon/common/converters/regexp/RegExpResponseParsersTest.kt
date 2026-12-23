package com.campsite1191.cove.media.googlecommon.common.converters.regexp

import com.campsite1191.cove.media.googlecommon.common.api.FileContent
import com.campsite1191.cove.media.googlecommon.common.converters.regexp.converter.RegExpConverterFactory
import com.campsite1191.cove.media.googlecommon.common.converters.regexp.converter.RegExpResponseParsers
import com.campsite1191.cove.media.youtubeapi.app.models.AppInfo
import com.campsite1191.cove.media.youtubeapi.app.models.ClientData
import com.campsite1191.cove.media.youtubeapi.app.models.PlayerData
import com.campsite1191.cove.media.youtubeapi.app.models.TvConfig
import com.campsite1191.cove.media.youtubeapi.innertube.ytcfg.YtCfgResult
import com.campsite1191.cove.media.youtubeapi.utils.ChannelId
import com.campsite1191.cove.media.youtubeapi.videoinfo.models.DashInfoContent
import com.campsite1191.cove.media.youtubeapi.videoinfo.models.DashInfoUrl
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.Retrofit

class RegExpResponseParsersTest {
    private fun parse(type: Class<*>, content: String): Any? {
        return RegExpResponseParsers.parser(type)?.invoke(content)
    }

    @Test
    fun unknownTypesFallBackToRetrofitsOtherConverters() {
        assertNull(RegExpResponseParsers.parser(String::class.java))
        assertNull(RegExpConverterFactory.create().responseBodyConverter(String::class.java, emptyArray(), null))
    }

    @Test
    fun factoryConvertsTheRequestedResponseModel() {
        val retrofit = Retrofit.Builder().baseUrl("https://example.com/").build()
        val converter = RegExpConverterFactory.create()
            .responseBodyConverter(AppInfo::class.java, emptyArray(), retrofit)

        val parsed = converter!!.convert(
            """
                "player_url":"/s/player/p/tv-player-ias.js"
            """.trimIndent().toResponseBody()
        )

        assertTrue(parsed is AppInfo)
        assertTrue((parsed as AppInfo).getPlayerUrl()!!.endsWith("/s/player/p/tv-player-ias.js"))
    }

    @Test
    fun fileContentTakesTheWholeBodyEvenWhenEmpty() {
        val parsed = parse(FileContent::class.java, "") as FileContent

        assertEquals("", parsed.content)
    }

    @Test
    fun appInfoUsesItsFirstMatchingClientUrlAndParsesTheOtherFields() {
        val content = """
            "player_url":"/s/player/p/tv-player-ias.js",
            id="base-js" src="/s/player/base/m=base",
            "visitorData":"VISITOR",
            "LIVING_ROOM_PO_TOKEN_ID":"TOKEN"
        """.trimIndent()

        val info = parse(AppInfo::class.java, content) as AppInfo

        assertTrue(info.getPlayerUrl()!!.endsWith("/s/player/p/tv-player-ias.js"))
        assertTrue(info.getClientUrl()!!.endsWith("/s/player/base/m=base"))
        assertEquals("VISITOR", info.getVisitorData())
        assertEquals("TOKEN", info.getLivingRoomPoTokenId())
    }

    @Test
    fun appInfoAcceptsBothCobaltClientUrlShapesWhenTheBaseScriptTagIsAbsent() {
        val cobalt = parse(AppInfo::class.java, "x.src = '/s/player/cobalt/m=base';") as AppInfo
        assertTrue(cobalt.getClientUrl()!!.endsWith("/s/player/cobalt/m=base"))

        val newCobalt = parse(AppInfo::class.java, "x.src = '/s/player/new'; x.id = 'base-js'") as AppInfo
        assertTrue(newCobalt.getClientUrl()!!.endsWith("/s/player/new"))
    }

    @Test
    fun appInfoIsNullWhenNoneOfItsFieldsMatch() {
        assertNull(parse(AppInfo::class.java, "no matching fields"))
    }

    @Test
    fun clientDataParsesTheCredentialsFromTheBaseScript() {
        val content = "clientId:\"abc.apps.googleusercontent.com\",\n\$abc:\"SECRET\""

        val data = parse(ClientData::class.java, content) as ClientData

        assertEquals("abc.apps.googleusercontent.com", data.getClientId())
        assertEquals("SECRET", data.getClientSecret())
    }

    @Test
    fun playerDataIsAlwaysAnInstanceAndParsesItsOptionalSignatureTimestamp() {
        val empty = parse(PlayerData::class.java, "no matching fields") as PlayerData
        assertNull(empty.getRawClientPlaybackNonceFunction())
        assertNull(empty.getSignatureTimestamp())

        val timestamp = parse(PlayerData::class.java, "signatureTimestamp:1234") as PlayerData
        assertEquals("1234", timestamp.getSignatureTimestamp())
    }

    @Test
    fun tvConfigParsesThePlayerUrlRequestKeyAndChallenge() {
        val content = """
            {"WEB_PLAYER_CONTEXT_CONFIG_ID_LIVING_ROOM_WATCH":{"enabled":true,"jsUrl":"/s/player/t/tv-player-ias-tcl.js"},"challengeRequestKey":"KEY","challengeParams":{"R":"raw","T":"x"}}
        """.trimIndent()

        val config = parse(TvConfig::class.java, content) as TvConfig

        assertTrue(config.getJsUrl()!!.endsWith("/s/player/t/tv-player-ias-tcl.js"))
        assertEquals("KEY", config.getChallengeRequestKey())
        assertEquals("raw", config.getChallenge())
    }

    @Test
    fun tvConfigIsNullWhenNoneOfItsFieldsMatch() {
        assertNull(parse(TvConfig::class.java, "no matching fields"))
    }

    @Test
    fun ytCfgResultExtractsTheConfigObject() {
        val result = parse(YtCfgResult::class.java, """ytcfg.set({"A":1});""") as YtCfgResult

        assertEquals("{\"A\":1}", result.ytCfg)
    }

    @Test
    fun channelIdComesFromTheCanonicalLink() {
        val result = parse(
            ChannelId::class.java,
            """<link rel="canonical" href="https://www.youtube.com/channel/UC123-abc">"""
        ) as ChannelId

        assertEquals("UC123-abc", result.channelId)
    }

    @Test
    fun dashInfoContentParsesItsHeadersAndReturnsNullWhenNoneMatch() {
        val content = "Sequence-Number: 12\nIngestion-Walltime-Us: 345000\nStream-Duration-Us: 678000\n"
        val info = parse(DashInfoContent::class.java, content) as DashInfoContent

        assertEquals(56_500, info.getSegmentDurationUs())
        assertEquals(0, info.getStartSegmentNum())
        assertNull(parse(DashInfoContent::class.java, "no matching headers"))
    }

    @Test
    fun dashInfoUrlParsesItsAttributesAndReturnsNullWhenNoneMatch() {
        val content = """
            <MPD minimumUpdatePeriod="PT5.000S" startNumber="123" yt:earliestMediaSequence="120" timeShiftBufferDepth="PT14400S" availabilityStartTime="2022-09-15T07:31:41" yt:mpdRequestTime="2022-09-16T23:04:59.728">
        """.trimIndent()
        val info = parse(DashInfoUrl::class.java, content) as DashInfoUrl

        assertEquals(5_000_000, info.getSegmentDurationUs())
        assertEquals(false, info.isSeekable())
        assertNull(parse(DashInfoUrl::class.java, "no matching attributes"))
    }
}
