package com.liskovsoft.smartyoutubetv2.sabr.manifest

import android.util.Base64
import androidx.media3.common.C
import androidx.media3.common.MimeTypes
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.protobuf.ByteString
import com.liskovsoft.mediaserviceinterfaces.data.MediaFormat
import com.liskovsoft.mediaserviceinterfaces.data.MediaItemFormatInfo
import com.liskovsoft.mediaserviceinterfaces.data.MediaSubtitle
import com.liskovsoft.smartyoutubetv2.sabr.parser.SabrStream
import com.liskovsoft.smartyoutubetv2.sabr.parser.models.SabrFormatMetadata
import com.liskovsoft.smartyoutubetv2.sabr.protos.videostreaming.StreamerContext.ClientName
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.Mockito.`when`
import org.mockito.Mockito.mock
import org.robolectric.annotation.Config
import java.util.Locale

@RunWith(AndroidJUnit4::class)
@Config(sdk = [31])
class SabrManifestBuilderTest {
    @Test
    fun preservesVisitorCookieAndExternalCaptionUrl() {
        val formatInfo = mock(MediaItemFormatInfo::class.java)
        val clientInfo = mock(MediaItemFormatInfo.ClientInfo::class.java)
        `when`(clientInfo.getClientName()).thenReturn("WEB")
        `when`(clientInfo.getClientVersion()).thenReturn("test")
        `when`(clientInfo.getOsName()).thenReturn("")
        `when`(clientInfo.getOsVersion()).thenReturn("")
        `when`(formatInfo.getClientInfo()).thenReturn(clientInfo)
        `when`(formatInfo.getLengthSeconds()).thenReturn("60")
        `when`(formatInfo.getMediaDurationMs()).thenAnswer {
            MediaItemFormatInfo.getMediaDurationMs(formatInfo.getAdaptiveFormats(), formatInfo.getLengthSeconds())
        }
        `when`(formatInfo.getVideoId()).thenReturn("test")
        `when`(formatInfo.getServerAbrStreamingUrl())
            .thenReturn("https://media.example/videoplayback")
        `when`(formatInfo.getAdaptiveFormats()).thenReturn(emptyList())
        `when`(formatInfo.getVisitorCookie()).thenReturn("VISITOR_INFO1_LIVE=test")
        val subtitle = mock(MediaSubtitle::class.java)
        `when`(subtitle.getMimeType()).thenReturn(MimeTypes.TEXT_VTT)
        `when`(subtitle.getLanguageCode()).thenReturn("en")
        `when`(subtitle.getVssId()).thenReturn("en")
        `when`(subtitle.getBaseUrl()).thenReturn("https://www.youtube.com/api/timedtext?lang=en")
        `when`(formatInfo.getSubtitles()).thenReturn(listOf(subtitle))

        val manifest = SabrManifestBuilder().build(formatInfo)

        assertEquals("VISITOR_INFO1_LIVE=test", manifest.visitorCookie)
        assertEquals(60_000, manifest.durationMs)
        val captions = manifest.getPeriod(0).adaptationSets[0]
        assertEquals(C.TRACK_TYPE_TEXT, captions.type)
        val representation = captions.representations[0]
        assertEquals(subtitle.getBaseUrl(), representation.baseUrl)
        assertEquals(MimeTypes.TEXT_VTT, representation.format.containerMimeType)
        assertEquals(1, representation.getIndex()!!.getSegmentCount(60_000_000))
    }

    /**
     * The iOS client's name is "iOS": on a Turkish device its upper case was "İOS" (dotted capital I), which no ClientName is, and
     * every SABR start with it threw
     */
    @Test
    fun theClientNameIsUpperCasedTheSameInAnyLocale() {
        val defaultLocale = Locale.getDefault()
        val clientInfo = mock(MediaItemFormatInfo.ClientInfo::class.java)
        `when`(clientInfo.getClientName()).thenReturn("iOS")
        `when`(clientInfo.getClientVersion()).thenReturn("test")
        `when`(clientInfo.getOsName()).thenReturn("iPhone")
        `when`(clientInfo.getOsVersion()).thenReturn("")

        try {
            Locale.setDefault(Locale.forLanguageTag("tr-TR"))

            assertEquals(ClientName.IOS, SabrManifestBuilder.createClientInfo(clientInfo).getClientName())
        } finally {
            Locale.setDefault(defaultLocale)
        }
    }

    /**
     * A video's length is its media's, to the ms: the longest of its formats. Its whole seconds (1972) are past the end
     * (9lKpEOEbr0U), where a stopped video's player didn't get ready
     */
    @Test
    fun aVideoLastsAsLongAsItsLongestFormat() {
        val formatInfo = videoFormatInfo("1972", false, format(1_971_719), format(1_971_792), format(1_971_741))

        val manifest = SabrManifestBuilder().build(formatInfo)

        assertEquals(1_971_792, manifest.durationMs)
    }

    /**
     * Formats without a length: the whole seconds, as before
     */
    @Test
    fun aVideoWithoutFormatLengthsLastsItsWholeSeconds() {
        val formatInfo = videoFormatInfo("1972", false, format(0), format(-1))

        assertEquals(1_972_000, SabrManifestBuilder().build(formatInfo).durationMs)
    }

    /**
     * A live stream's formats aren't its length: it spans the DASH live manifest's 48 hours from its start segment. Unset, the player
     * had no duration (SABR representations have no index), and the app's live position is the player's duration less a buffer.
     */
    @Test
    fun aLiveStreamSpansTheDashLiveWindow() {
        val formatInfo = videoFormatInfo("0", true, format(1_971_792))

        val manifest = SabrManifestBuilder().build(formatInfo)

        assertEquals(LIVE_WINDOW_MS, manifest.durationMs)
        assertTrue(manifest.isLive())
    }

    /**
     * The server's times are the media's: less the start segment's (as the DASH live manifest's), they're the timeline's
     */
    @Test
    fun aLiveStreamsTimelineStartsAtItsStartSegment() {
        val formatInfo = videoFormatInfo("0", true, liveAudio(2))
        `when`(formatInfo.getStartSegmentTimeUs()).thenReturn(START_SEGMENT_TIME_US)
        `when`(formatInfo.getStartSegmentNum()).thenReturn(391_522)
        `when`(formatInfo.getSegmentDurationUs()).thenReturn(4_999_839)

        val manifest = SabrManifestBuilder().build(formatInfo)

        val audio = manifest.getPeriod(0).adaptationSets[0].representations[0]
        assertEquals(START_SEGMENT_TIME_US, audio.presentationTimeOffsetUs)
        assertEquals(2, manifest.liveSegmentTargetDurationSec)
    }

    @Test
    fun aLiveSegmentsTargetIsTheFormatsElseTheHeadsAverage() {
        val average = videoFormatInfo("0", true, liveAudio(0))
        `when`(average.getSegmentDurationUs()).thenReturn(999_986)
        assertEquals(1, SabrManifestBuilder().build(average).liveSegmentTargetDurationSec)

        val none = videoFormatInfo("0", true, liveAudio(0))
        assertEquals(5, SabrManifestBuilder().build(none).liveSegmentTargetDurationSec)
    }

    /**
     * A finished stream is a video: its length, no live timeline
     */
    @Test
    fun aFinishedStreamIsAVideo() {
        val formatInfo = videoFormatInfo("2031", false, format(2_030_910))

        val manifest = SabrManifestBuilder().build(formatInfo)

        assertEquals(2_030_910, manifest.durationMs)
        assertEquals(SabrManifest.NOT_LIVE, manifest.liveSegmentTargetDurationSec)
    }

    /**
     * Fetched again before they expire (SmartTube #6478): the same client's streams, with each format as it was, are played on with.
     * The next request of a track goes to their URL, with their config and poToken.
     */
    @Test
    fun streamsFetchedAgainWithTheSameFormatsArePlayedOnWith() {
        val manifest = SabrManifestBuilder().build(
            sabrFormatInfo("https://rr1---sn-old.googlevideo.com/videoplayback", "b2xk", "b2xk", "WEB", audio("1700000000000000"))
        )
        val stream = manifest.getSabrStream(C.TRACK_TYPE_AUDIO)

        assertTrue(
            SabrManifestBuilder.refresh(
                manifest,
                sabrFormatInfo("https://rr2---sn-new.googlevideo.com/videoplayback", "bmV3", "cG90", "WEB", audio("1700000000000000"))
            )
        )

        assertTrue(stream.getUrl().startsWith("https://rr2---sn-new.googlevideo.com/"))
        assertTrue(manifest.getRequestUrl(C.TRACK_TYPE_AUDIO).startsWith("https://rr2---sn-new.googlevideo.com/"))
        val request = manifest.createVideoPlaybackAbrRequest(C.TRACK_TYPE_AUDIO, false)
        assertEquals(bytes("bmV3"), request.getVideoPlaybackUstreamerConfig())
        assertEquals(bytes("cG90"), request.getStreamerContext().getPoToken())
    }

    /**
     * Another format (here its last modified time), another client, another video, or a live stream's: the requests name the formats
     * and the client, the old streams stay
     */
    @Test
    fun streamsFetchedAgainThatDontFitAreNotPlayedOnWith() {
        val manifest = SabrManifestBuilder().build(
            sabrFormatInfo("https://rr1---sn-old.googlevideo.com/videoplayback", "b2xk", "b2xk", "WEB", audio("1700000000000000"))
        )
        val stream = manifest.getSabrStream(C.TRACK_TYPE_AUDIO)
        val otherVideo = sabrFormatInfo(
            "https://rr2---sn-new.googlevideo.com/videoplayback", "bmV3", "cG90", "WEB",
            audio("1700000000000000")
        )
        `when`(otherVideo.getVideoId()).thenReturn("other")
        val live = sabrFormatInfo(
            "https://rr2---sn-new.googlevideo.com/videoplayback", "bmV3", "cG90", "WEB",
            audio("1700000000000000")
        )
        `when`(live.isLive()).thenReturn(true)

        assertFalse(
            SabrManifestBuilder.refresh(
                manifest,
                sabrFormatInfo("https://rr2---sn-new.googlevideo.com/videoplayback", "bmV3", "cG90", "WEB", audio("1800000000000000"))
            )
        )
        assertFalse(
            SabrManifestBuilder.refresh(
                manifest,
                sabrFormatInfo("https://rr2---sn-new.googlevideo.com/videoplayback", "bmV3", "cG90", "TVHTML5", audio("1700000000000000"))
            )
        )
        assertFalse(SabrManifestBuilder.refresh(manifest, otherVideo))
        assertFalse(SabrManifestBuilder.refresh(manifest, live))

        assertTrue(stream.getUrl().startsWith("https://rr1---sn-old.googlevideo.com/"))
        assertEquals(bytes("b2xk"), manifest.createVideoPlaybackAbrRequest(C.TRACK_TYPE_AUDIO, false).getVideoPlaybackUstreamerConfig())
    }

    /**
     * The server's AI upscale is marked 'sr=1' among the xTags: percent-encoded or not, as a token of its own
     */
    @Test
    fun tellsSuperResolutionTokens() {
        assertFalse(SabrManifestBuilder.isSuperResolution(null))
        assertFalse(SabrManifestBuilder.isSuperResolution("CggKA2RyYxIBMQ"))
        assertFalse(SabrManifestBuilder.isSuperResolution("sr=0"))
        assertFalse(SabrManifestBuilder.isSuperResolution("xsr=1"))
        assertTrue(SabrManifestBuilder.isSuperResolution("sr=1"))
        assertTrue(SabrManifestBuilder.isSuperResolution("sr%3D1"))
        assertTrue(SabrManifestBuilder.isSuperResolution("acont=cont.1;sr=1"))
    }

    @Test
    fun marksSuperResolutionFormats() {
        val upscaled = audio("123")
        `when`(upscaled.getXtags()).thenReturn("acont=cont.1;sr=1")

        val manifest = SabrManifestBuilder().build(videoFormatInfo("60", false, upscaled))
        val format = manifest.getPeriod(0).adaptationSets[0].representations[0].format

        assertTrue(SabrFormatMetadata.from(format)!!.isSr)
    }

    /**
     * The format carries its color metadata so Media3 hands it to the decoder (see VideoColorInfo)
     */
    @Test
    fun videoFormatCarriesColorInfo() {
        val video = mock(MediaFormat::class.java)
        `when`(video.getITag()).thenReturn("337")
        `when`(video.getMimeType()).thenReturn("video/webm; codecs=\"vp9.2\"")
        `when`(video.getBitrate()).thenReturn("12000000")
        `when`(video.getWidth()).thenReturn(3840)
        `when`(video.getHeight()).thenReturn(2160)
        `when`(video.getFps()).thenReturn("60")
        `when`(video.getGlobalSegmentList()).thenReturn(null)
        `when`(video.getSegmentUrlList()).thenReturn(null)

        val manifest = SabrManifestBuilder().build(videoFormatInfo("60", false, video))
        val format = manifest.getPeriod(0).adaptationSets[0].representations[0].format

        assertEquals(C.COLOR_SPACE_BT2020, format.colorInfo!!.colorSpace)
        assertEquals(C.COLOR_TRANSFER_ST2084, format.colorInfo!!.colorTransfer)
        assertEquals(10, format.colorInfo!!.lumaBitdepth)
    }

    private fun sabrFormatInfo(
        url: String, ustreamerConfig: String, poToken: String, client: String,
        vararg formats: MediaFormat
    ): MediaItemFormatInfo {
        val formatInfo = videoFormatInfo("60", false, *formats)
        val clientInfo = mock(MediaItemFormatInfo.ClientInfo::class.java)
        `when`(clientInfo.getClientName()).thenReturn(client)
        `when`(clientInfo.getClientVersion()).thenReturn("test")
        `when`(clientInfo.getOsName()).thenReturn("")
        `when`(clientInfo.getOsVersion()).thenReturn("")
        `when`(formatInfo.getClientInfo()).thenReturn(clientInfo)
        `when`(formatInfo.getServerAbrStreamingUrl()).thenReturn(url)
        `when`(formatInfo.getVideoPlaybackUstreamerConfig()).thenReturn(ustreamerConfig)
        `when`(formatInfo.getPoToken()).thenReturn(poToken)

        return formatInfo
    }

    /**
     * An audio format of a video, as TV answers it: last modified at the time given
     */
    private fun audio(lmt: String): MediaFormat {
        val format = mock(MediaFormat::class.java)
        `when`(format.getITag()).thenReturn("140")
        `when`(format.getMimeType()).thenReturn("audio/mp4; codecs=\"mp4a.40.2\"")
        `when`(format.getLmt()).thenReturn(lmt)
        `when`(format.getXtags()).thenReturn("CggKA2RyYxIBMQ")
        `when`(format.getGlobalSegmentList()).thenReturn(null) // a mock's empty list is an OTF format's
        `when`(format.getSegmentUrlList()).thenReturn(null)

        return format
    }

    private fun bytes(base64: String): ByteString {
        return ByteString.copyFrom(Base64.decode(base64, Base64.URL_SAFE))
    }

    private fun videoFormatInfo(lengthSeconds: String, isLive: Boolean, vararg formats: MediaFormat): MediaItemFormatInfo {
        val formatInfo = mock(MediaItemFormatInfo::class.java)
        val clientInfo = mock(MediaItemFormatInfo.ClientInfo::class.java)
        `when`(clientInfo.getClientName()).thenReturn("WEB")
        `when`(clientInfo.getClientVersion()).thenReturn("test")
        `when`(clientInfo.getOsName()).thenReturn("")
        `when`(clientInfo.getOsVersion()).thenReturn("")
        `when`(formatInfo.getClientInfo()).thenReturn(clientInfo)
        `when`(formatInfo.getLengthSeconds()).thenReturn(lengthSeconds)
        `when`(formatInfo.isLive()).thenReturn(isLive)
        `when`(formatInfo.getMediaDurationMs()).thenAnswer {
            MediaItemFormatInfo.getMediaDurationMs(formatInfo.getAdaptiveFormats(), formatInfo.getLengthSeconds())
        }
        `when`(formatInfo.getVideoId()).thenReturn("test")
        `when`(formatInfo.getServerAbrStreamingUrl()).thenReturn("https://media.example/videoplayback")
        `when`(formatInfo.getAdaptiveFormats()).thenReturn(formats.toList())

        return formatInfo
    }

    /**
     * A live stream's audio format, as TV answers it (no URL, no index range)
     */
    private fun liveAudio(targetDurationSec: Int): MediaFormat {
        val format = mock(MediaFormat::class.java)
        `when`(format.getITag()).thenReturn("140")
        `when`(format.getMimeType()).thenReturn("audio/mp4; codecs=\"mp4a.40.2\"")
        `when`(format.getTargetDurationSec()).thenReturn(targetDurationSec)
        `when`(format.getGlobalSegmentList()).thenReturn(null) // a mock's empty list is an OTF format's
        `when`(format.getSegmentUrlList()).thenReturn(null)

        return format
    }

    /**
     * Its approxDurationMs only: not a DASH format the manifest takes
     */
    private fun format(approxDurationMs: Int): MediaFormat {
        val format = mock(MediaFormat::class.java)
        `when`(format.getApproxDurationMs()).thenReturn(approxDurationMs)

        return format
    }

    private companion object {
        private const val LIVE_WINDOW_MS = 48L * 60 * 60 * 1_000L
        private const val START_SEGMENT_TIME_US = 1_957_547_035_080L
    }
}
