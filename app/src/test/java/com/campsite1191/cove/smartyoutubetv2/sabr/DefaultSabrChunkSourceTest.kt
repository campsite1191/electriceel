package com.campsite1191.cove.media.sabr

import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.common.TrackGroup
import androidx.media3.common.util.Util
import androidx.media3.datasource.ByteArrayDataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.decoder.DecoderInputBuffer
import androidx.media3.exoplayer.FormatHolder
import androidx.media3.exoplayer.LoadingInfo
import androidx.media3.exoplayer.source.LoadEventInfo
import androidx.media3.exoplayer.source.MediaLoadData
import androidx.media3.exoplayer.source.SampleQueue
import androidx.media3.exoplayer.source.SampleStream
import androidx.media3.exoplayer.source.chunk.BaseMediaChunkOutput
import androidx.media3.exoplayer.source.chunk.Chunk
import androidx.media3.exoplayer.source.chunk.ChunkHolder
import androidx.media3.exoplayer.source.chunk.ContainerMediaChunk
import androidx.media3.exoplayer.source.chunk.InitializationChunk
import androidx.media3.exoplayer.source.chunk.MediaChunk
import androidx.media3.exoplayer.source.chunk.SingleSampleMediaChunk
import androidx.media3.exoplayer.trackselection.FixedTrackSelection
import androidx.media3.exoplayer.upstream.DefaultAllocator
import androidx.media3.exoplayer.upstream.DefaultLoadErrorHandlingPolicy
import androidx.media3.exoplayer.upstream.LoadErrorHandlingPolicy.LoadErrorInfo
import androidx.media3.exoplayer.upstream.LoaderErrorThrower
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.campsite1191.cove.media.sabr.manifest.AdaptationSet
import com.campsite1191.cove.media.sabr.manifest.Period
import com.campsite1191.cove.media.sabr.manifest.RangedUri
import com.campsite1191.cove.media.sabr.manifest.Representation
import com.campsite1191.cove.media.sabr.manifest.SabrManifest
import com.campsite1191.cove.media.sabr.manifest.SegmentBase.SingleSegmentBase
import com.campsite1191.cove.media.sabr.protos.videostreaming.StreamerContext.ClientInfo
import java.io.IOException
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.ArgumentMatchers.anyString
import org.mockito.Mockito.never
import org.mockito.Mockito.spy
import org.mockito.Mockito.verify
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [31])
class DefaultSabrChunkSourceTest {
    @Test
    fun webvttUsesCaptionGetInsteadOfSabrContainer() {
        assertRawTextRequest(MimeTypes.TEXT_VTT)
    }

    @Test
    fun ttmlUsesCaptionGetInsteadOfSabrContainer() {
        assertRawTextRequest(MimeTypes.APPLICATION_TTML)
    }

    @Test
    fun textWithoutContainerMimeTypeUsesCaptionGet() {
        assertRawTextRequest(null)
    }

    @Test
    fun enablingSubtitlesMidPlaybackKeepsOriginalCueTimestamps() {
        val manifest = createManifest(createTextFormat(MimeTypes.TEXT_VTT), DURATION_MS)
        val source = createSource(manifest)
        val out = ChunkHolder()

        source.getNextChunk(
            LoadingInfo.Builder().setPlaybackPositionUs(30_000_000).build(),
            30_000_000,
            emptyList(),
            out
        )

        assertTrue(out.chunk is SingleSampleMediaChunk)
        assertEquals(0, out.chunk!!.startTimeUs)
        assertEquals(DURATION_MS * 1_000, out.chunk!!.endTimeUs)
    }

    @Test
    fun loadedCaptionFileEndsStreamEvenWhenDurationIsUnknown() {
        val manifest = createManifest(createTextFormat(MimeTypes.TEXT_VTT), C.TIME_UNSET)
        val source = createSource(manifest)
        val out = ChunkHolder()
        source.getNextChunk(LoadingInfo.Builder().setPlaybackPositionUs(0).build(), 0, emptyList(), out)
        val captionChunk = out.chunk as MediaChunk
        out.clear()

        source.getNextChunk(
            LoadingInfo.Builder().setPlaybackPositionUs(0).build(),
            C.TIME_UNSET,
            listOf(captionChunk),
            out
        )

        assertTrue(out.endOfStream)
        assertNull(out.chunk)
    }

    @Test
    fun seekingWithEmptyQueueReloadsTheWholeCaptionFile() {
        val manifest = createManifest(createTextFormat(MimeTypes.TEXT_VTT), DURATION_MS)
        val source = createSource(manifest)
        val out = ChunkHolder()
        source.getNextChunk(
            LoadingInfo.Builder().setPlaybackPositionUs(30_000_000).build(),
            30_000_000,
            emptyList(),
            out
        )
        out.clear()

        source.getNextChunk(
            LoadingInfo.Builder().setPlaybackPositionUs(5_000_000).build(),
            5_000_000,
            emptyList(),
            out
        )

        assertTrue(out.chunk is SingleSampleMediaChunk)
        assertEquals(CAPTION_URL, out.chunk!!.dataSpec.uri.toString())
        assertEquals(0, out.chunk!!.startTimeUs)
        assertFalse(out.endOfStream)
    }

    @Test
    fun loadsCaptionBytesAsOneTextSample() {
        val format = createTextFormat(MimeTypes.TEXT_VTT)
        val source = createSource(createManifest(format, DURATION_MS))
        val out = ChunkHolder()
        source.getNextChunk(LoadingInfo.Builder().setPlaybackPositionUs(0).build(), 0, emptyList(), out)
        assertTrue(out.chunk is SingleSampleMediaChunk)
        val chunk = out.chunk as SingleSampleMediaChunk
        val sampleQueue = SampleQueue.createWithoutDrm(DefaultAllocator(true, 1024))
        chunk.init(
            BaseMediaChunkOutput(
                intArrayOf(C.TRACK_TYPE_TEXT),
                arrayOf(sampleQueue)
            )
        )

        chunk.load()
        source.onChunkLoadCompleted(chunk)

        assertTrue(chunk.isLoadCompleted)
        assertEquals(1, sampleQueue.getWriteIndex())
        val formatHolder = FormatHolder()
        val buffer = DecoderInputBuffer(DecoderInputBuffer.BUFFER_REPLACEMENT_MODE_NORMAL)
        assertEquals(
            C.RESULT_FORMAT_READ,
            sampleQueue.read(
                formatHolder,
                buffer,
                SampleStream.FLAG_REQUIRE_FORMAT or SampleStream.FLAG_PEEK,
                false
            )
        )
        assertEquals(MimeTypes.TEXT_VTT, formatHolder.format!!.sampleMimeType)
        assertEquals(C.RESULT_BUFFER_READ, sampleQueue.read(formatHolder, buffer, SampleStream.FLAG_PEEK, false))
        assertEquals(0, buffer.timeUs)
        buffer.flip()
        val actual = ByteArray(buffer.data!!.remaining())
        buffer.data!!.get(actual)
        assertArrayEquals(CAPTIONS, actual)
        out.clear()
        source.getNextChunk(
            LoadingInfo.Builder().setPlaybackPositionUs(0).build(),
            chunk.endTimeUs,
            listOf(chunk),
            out
        )
        assertTrue(out.endOfStream)
        assertNull(out.chunk)
        sampleQueue.reset()
    }

    @Test
    fun captionRequestIncludesVisitorCookieWithoutSabrHeaders() {
        val manifest = createManifest(
            DURATION_MS,
            "VISITOR_INFO1_LIVE=test",
            createAdaptationSet(createTextFormat(MimeTypes.TEXT_VTT), C.TRACK_TYPE_TEXT)
        )
        val out = ChunkHolder()

        createSource(manifest).getNextChunk(LoadingInfo.Builder().setPlaybackPositionUs(0).build(), 0, emptyList(), out)

        assertEquals(
            mapOf("Cookie" to "VISITOR_INFO1_LIVE=test"),
            out.chunk!!.dataSpec.httpRequestHeaders
        )
        assertEquals(CAPTION_URL, out.chunk!!.dataSpec.uri.toString())
    }

    @Test
    fun enablingCaptionsDoesNotAdvertiseThemAsSabrFormats() {
        val video = createVideoFormat()
        val manifest = createManifest(
            DURATION_MS,
            null,
            createAdaptationSet(video, C.TRACK_TYPE_VIDEO),
            createAdaptationSet(createTextFormat(MimeTypes.TEXT_VTT), C.TRACK_TYPE_TEXT)
        )
        val videoSource = createSource(manifest, 0)
        createSource(manifest, 1)
        val out = ChunkHolder()

        videoSource.getNextChunk(LoadingInfo.Builder().setPlaybackPositionUs(0).build(), 0, emptyList(), out)

        assertTrue(out.chunk is ContainerMediaChunk)
        assertEquals(
            0,
            manifest.createVideoPlaybackAbrRequest(C.TRACK_TYPE_VIDEO, true)
                .preferred_subtitle_format_ids.size
        )
        assertEquals(
            1,
            manifest.createVideoPlaybackAbrRequest(C.TRACK_TYPE_VIDEO, true)
                .preferred_video_format_ids.size
        )
    }

    @Test
    fun captionNetworkErrorsDoNotSwitchSabrCdn() {
        val manifest = spy(createManifest(createTextFormat(MimeTypes.TEXT_VTT), DURATION_MS))
        val source = createSource(manifest)
        val out = ChunkHolder()
        source.getNextChunk(LoadingInfo.Builder().setPlaybackPositionUs(0).build(), 0, emptyList(), out)

        val handled = source.onChunkLoadError(
            out.chunk!!,
            true,
            LoadErrorInfo(
                LoadEventInfo(0, out.chunk!!.dataSpec, out.chunk!!.dataSpec.uri, emptyMap(), 0, 0, 0),
                MediaLoadData(C.DATA_TYPE_MEDIA),
                IOException("caption connection failed"),
                1
            ),
            DefaultLoadErrorHandlingPolicy()
        )

        assertFalse(handled)
        verify(manifest, never()).maybeUseNextCdn(anyString())
    }

    @Test
    fun videoStillUsesSabrContainerPost() {
        assertSabrRequest(createVideoFormat(), C.TRACK_TYPE_VIDEO)
    }

    @Test
    fun audioStillUsesSabrContainerPost() {
        val audio = Format.Builder().setId("140").setLabel(null).setContainerMimeType(MimeTypes.AUDIO_MP4)
            .setSampleMimeType(MimeTypes.AUDIO_AAC).setCodecs(null).setAverageBitrate(128_000).setChannelCount(2)
            .setSampleRate(44_100).setSelectionFlags(0).setRoleFlags(0).setLanguage("en").build()
        assertSabrRequest(audio, C.TRACK_TYPE_AUDIO)
    }

    @Test
    fun videoInitializationStillUsesSabrPost() {
        val representation = Representation.newInstance(
            createVideoFormat(),
            SABR_URL,
            SingleSegmentBase(RangedUri(null, 0, 100), 1, 0, 0, 0)
        )
        val manifest = createManifest(
            DURATION_MS,
            null,
            AdaptationSet(0, C.TRACK_TYPE_VIDEO, listOf(representation))
        )
        val out = ChunkHolder()

        createSource(manifest).getNextChunk(LoadingInfo.Builder().setPlaybackPositionUs(0).build(), 0, emptyList(), out)

        assertTrue(out.chunk is InitializationChunk)
        assertEquals(DataSpec.HTTP_METHOD_POST, out.chunk!!.dataSpec.httpMethod)
        assertEquals(SABR_URL + "&rn=0", out.chunk!!.dataSpec.uri.toString())
    }

    private fun assertSabrRequest(format: Format, trackType: Int) {
        val manifest = createManifest(
            DURATION_MS,
            "VISITOR_INFO1_LIVE=test",
            createAdaptationSet(format, trackType)
        )
        val out = ChunkHolder()

        createSource(manifest).getNextChunk(LoadingInfo.Builder().setPlaybackPositionUs(0).build(), 0, emptyList(), out)

        assertTrue(out.chunk is ContainerMediaChunk)
        assertEquals(DataSpec.HTTP_METHOD_POST, out.chunk!!.dataSpec.httpMethod)
        assertEquals(SABR_URL + "&rn=0", out.chunk!!.dataSpec.uri.toString())
        assertEquals("application/x-protobuf", out.chunk!!.dataSpec.httpRequestHeaders!!["Content-Type"])
        assertFalse(out.chunk!!.dataSpec.httpRequestHeaders!!.containsKey("Cookie"))
        assertTrue(out.chunk!!.dataSpec.httpBody!!.size > 0)
    }

    private fun assertRawTextRequest(containerMimeType: String?) {
        val manifest = createManifest(createTextFormat(containerMimeType), DURATION_MS)
        val source = createSource(manifest)
        val out = ChunkHolder()

        source.getNextChunk(LoadingInfo.Builder().setPlaybackPositionUs(0).build(), 0, emptyList(), out)

        assertTrue(out.chunk is SingleSampleMediaChunk)
        assertEquals(CAPTION_URL, out.chunk!!.dataSpec.uri.toString())
        assertEquals(DataSpec.HTTP_METHOD_GET, out.chunk!!.dataSpec.httpMethod)
        assertNull(out.chunk!!.dataSpec.httpBody)
        assertTrue(out.chunk!!.dataSpec.httpRequestHeaders!!.isEmpty())
        assertEquals(-1, manifest.getSabrRequestNumber())
    }

    private fun createTextFormat(containerMimeType: String?): Format = Format.Builder().setId("en").setLabel(null).setContainerMimeType(containerMimeType)
        .setSampleMimeType(if (containerMimeType == null) MimeTypes.TEXT_VTT else containerMimeType).setCodecs(null)
        .setAverageBitrate(Format.NO_VALUE).setSelectionFlags(0).setRoleFlags(C.ROLE_FLAG_SUBTITLE).setLanguage("en").build()

    private fun createManifest(format: Format, durationMs: Long): SabrManifest = createManifest(durationMs, null, createAdaptationSet(format, C.TRACK_TYPE_TEXT))

    private fun createVideoFormat(): Format = Format.Builder().setId("137").setLabel(null).setContainerMimeType(MimeTypes.VIDEO_MP4)
        .setSampleMimeType(MimeTypes.VIDEO_H264).setCodecs(null).setAverageBitrate(1_000_000).setWidth(1920)
        .setHeight(1080).setFrameRate(30f).setSelectionFlags(0).setRoleFlags(0).build()

    private fun createAdaptationSet(format: Format, trackType: Int): AdaptationSet {
        val representation = Representation.newInstance(
            format,
            if (trackType == C.TRACK_TYPE_TEXT) CAPTION_URL else SABR_URL,
            SingleSegmentBase()
        )
        return AdaptationSet(trackType, trackType, listOf(representation))
    }

    private fun createManifest(
        durationMs: Long,
        visitorCookie: String?,
        vararg adaptationSets: AdaptationSet
    ): SabrManifest {
        val period = Period("test", 0, listOf(*adaptationSets))
        return SabrManifest(
            C.TIME_UNSET, durationMs, 1_500, false,
            C.TIME_UNSET, C.TIME_UNSET, C.TIME_UNSET, C.TIME_UNSET,
            listOf(period), SABR_URL, "", null, "test",
            ClientInfo(), visitorCookie
        )
    }

    private fun createSource(manifest: SabrManifest): DefaultSabrChunkSource = createSource(manifest, 0)

    private fun createSource(manifest: SabrManifest, adaptationSetIndex: Int): DefaultSabrChunkSource {
        val adaptationSet = manifest.getPeriod(0).adaptationSets[adaptationSetIndex]
        val format = adaptationSet.representations[0].format
        return DefaultSabrChunkSource(
            object : LoaderErrorThrower {
                override fun maybeThrowError() {}
                override fun maybeThrowError(errorCode: Int) {}
            },
            manifest,
            0,
            intArrayOf(adaptationSetIndex),
            FixedTrackSelection(TrackGroup(format), 0),
            adaptationSet.type,
            ByteArrayDataSource(CAPTIONS),
            1
        )
    }

    private companion object {
        private const val CAPTION_URL = "https://www.youtube.com/api/timedtext?v=test&lang=en&fmt=vtt"
        private const val SABR_URL = "https://rr1---sn-primary.googlevideo.com/videoplayback?" +
            "mn=sn-primary%2Csn-secondary"
        private const val DURATION_MS = 60_000L
        private val CAPTIONS = Util.getUtf8Bytes("WEBVTT\n\n00:00:01.000 --> 00:00:03.000\nTest captions\n")
    }
}
