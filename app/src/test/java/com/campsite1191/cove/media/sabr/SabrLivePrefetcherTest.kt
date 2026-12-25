package com.campsite1191.cove.media.sabr

import android.net.Uri
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.common.TrackGroup
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.TransferListener
import androidx.media3.exoplayer.LoadingInfo
import androidx.media3.exoplayer.source.chunk.Chunk
import androidx.media3.exoplayer.source.chunk.ChunkHolder
import androidx.media3.exoplayer.source.chunk.MediaChunk
import androidx.media3.exoplayer.trackselection.FixedTrackSelection
import androidx.media3.exoplayer.upstream.LoaderErrorThrower
import androidx.media3.test.utils.FakeExtractorInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.campsite1191.cove.media.sabr.manifest.AdaptationSet
import com.campsite1191.cove.media.sabr.manifest.Period
import com.campsite1191.cove.media.sabr.manifest.Representation
import com.campsite1191.cove.media.sabr.manifest.SabrManifest
import com.campsite1191.cove.media.sabr.manifest.SegmentBase.SegmentTemplate
import com.campsite1191.cove.media.sabr.manifest.UrlTemplate
import com.campsite1191.cove.media.sabr.parser.SabrStream
import com.campsite1191.cove.media.sabr.parser.misc.SabrExtractorInput
import com.campsite1191.cove.media.sabr.parser.ump.UMPPartId
import com.campsite1191.cove.media.sabr.protos.misc.FormatId
import com.campsite1191.cove.media.sabr.protos.videostreaming.FormatInitializationMetadata
import com.campsite1191.cove.media.sabr.protos.videostreaming.LiveMetadata
import com.campsite1191.cove.media.sabr.protos.videostreaming.MediaHeader
import com.campsite1191.cove.media.sabr.protos.videostreaming.StreamerContext.ClientInfo
import com.campsite1191.cove.media.sabr.protos.videostreaming.VideoPlaybackAbrRequest
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.util.Collections
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * A live stream with 1 s segments: an edge answers a request for a segment it hasn't cached in about a second, so the next segments are
 * asked for while the player loads one, and their responses are what the player's requests get
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [31])
class SabrLivePrefetcherTest {
    @Test
    fun thePlayersRequestGetsTheResponseFetchedAhead() {
        val factory = RecordingFactory(RESPONSE)
        val prefetcher = SabrLivePrefetcher(factory, null)
        val upstream = RecordingDataSource(byteArrayOf(9))

        prefetcher.prefetch(ITAG, SEQUENCE.toLong(), spec(), 1_000)
        val dataSource = prefetcher.dataSourceFor(ITAG, SEQUENCE.toLong(), upstream)

        assertArrayEquals(RESPONSE, readAll(dataSource))
        assertEquals(0, upstream.opened)
        assertEquals(1, factory.sources.size)
    }

    @Test
    fun aFailedFetchIsAskedAgain() {
        val prefetcher = SabrLivePrefetcher(RecordingFactory(null), null)
        val upstream = RecordingDataSource(byteArrayOf(9))

        prefetcher.prefetch(ITAG, SEQUENCE.toLong(), spec(), 1_000)

        assertArrayEquals(byteArrayOf(9), readAll(prefetcher.dataSourceFor(ITAG, SEQUENCE.toLong(), upstream)))
        assertEquals(1, upstream.opened)
    }

    /**
     * At the start of a stream the server may answer with a burst toward its 15 s readahead (over 8 MB for a 2 s segment of 1440p): it
     * isn't kept, the player asks itself, and nothing more is asked for ahead for a while
     */
    @Test
    fun aBurstIsntKeptAndPausesThePrefetch() {
        val factory = RecordingFactory(ByteArray(2_000))
        val prefetcher = SabrLivePrefetcher(factory, null)
        val upstream = RecordingDataSource(byteArrayOf(9))

        prefetcher.prefetch(ITAG, SEQUENCE.toLong(), spec(), 1_000)
        assertArrayEquals(byteArrayOf(9), readAll(prefetcher.dataSourceFor(ITAG, SEQUENCE.toLong(), upstream)))
        prefetcher.prefetch(ITAG, (SEQUENCE + 1).toLong(), spec(), 1_000)

        assertEquals(1, upstream.opened)
        assertEquals(1, factory.sources.size)
    }

    @Test
    fun aResponseIsKeptUpToAFewSegmentsOfTheFormat() {
        assertEquals(1024 * 1024, SabrLivePrefetcher.getMaxResponseBytes(144_000, 1_000L, 1)) // audio: at least 1 MB
        assertEquals(5_625_000, SabrLivePrefetcher.getMaxResponseBytes(9_000_000, 2_000L, 1)) // 1440p: 2.5 segments
        assertEquals(12 * 1024 * 1024, SabrLivePrefetcher.getMaxResponseBytes(25_000_000, 2_000L, 1)) // 4K: at most 12 MB
        assertEquals(2_531_250, SabrLivePrefetcher.getMaxResponseBytes(4_500_000, 1_000L, 3)) // 3 segments of 1080p: 4.5 segments
    }

    /**
     * A response that brought several segments (audio's do): the ones asked for ahead before the next one asked for won't be read
     */
    @Test
    fun earlierSegmentsAreDroppedAndAnotherFormatIsntServed() {
        val factory = RecordingFactory(RESPONSE)
        val prefetcher = SabrLivePrefetcher(factory, null)
        val upstream = RecordingDataSource(byteArrayOf(9))
        prefetcher.prefetch(ITAG, SEQUENCE.toLong(), spec(), 1_000)
        prefetcher.prefetch(ITAG, (SEQUENCE + 1).toLong(), spec(), 1_000)
        prefetcher.prefetch(ITAG, (SEQUENCE + 2).toLong(), spec(), 1_000)

        assertSame(upstream, prefetcher.dataSourceFor(251, (SEQUENCE + 2).toLong(), upstream))
        assertTrue(prefetcher.dataSourceFor(ITAG, (SEQUENCE + 2).toLong(), upstream) is SabrLivePrefetcher.PrefetchedDataSource)
        assertSame(upstream, prefetcher.dataSourceFor(ITAG, (SEQUENCE + 1).toLong(), upstream))
        assertSame(upstream, prefetcher.dataSourceFor(ITAG, SEQUENCE.toLong(), upstream))
    }

    /**
     * After a segment arrived: the player's next request is its own, the three after it are asked for ahead, as if each one before them
     * were the newest received (by number); none past the head, which the server would hold until it exists
     */
    @Test
    fun theNextSegmentsUpToTheHeadAreAskedForAhead() {
        val factory = RecordingFactory(RESPONSE)
        val manifest = liveManifest(1)
        val source = source(manifest)
        source.enableLivePrefetch(factory, null)
        val previous = firstChunk(source) // a seek: the stream is reset
        receive(manifest.getSabrStream(C.TRACK_TYPE_AUDIO), SEQUENCE + 3)
        val out = ChunkHolder()

        source.getNextChunk(LoadingInfo.Builder().setPlaybackPositionUs(0).build(), 0, listOf(previous), out)

        assertEquals(2, factory.sources.size) // SEQUENCE + 2 and + 3: + 4 is past the head
        val first = VideoPlaybackAbrRequest.ADAPTER.decode(opened(factory.sources[0]).httpBody!!)
        assertEquals(SEQUENCE + 1, first.buffered_ranges[0].start_segment_index)
        assertEquals(START_MS + 1_000, first.buffered_ranges[0].start_time_ms)
        val second = VideoPlaybackAbrRequest.ADAPTER.decode(opened(factory.sources[1]).httpBody!!)
        assertEquals(SEQUENCE + 2, second.buffered_ranges[0].start_segment_index)
    }

    /**
     * Behind the head, a response holds the segments after the one asked for too (3 of a 1 s stream): the ones asked for ahead are as
     * far apart. One by one, each segment came in 3 responses, and 2 of them weren't read: 3x the bytes for as long as the player
     * stayed behind the head (2026-11-15).
     */
    @Test
    fun theSegmentsAskedForAheadAreAsFarApartAsAResponseHolds() {
        val factory = RecordingFactory(RESPONSE)
        val manifest = liveManifest(1)
        val source = source(manifest)
        source.enableLivePrefetch(factory, null)
        val sabrStream = manifest.getSabrStream(C.TRACK_TYPE_AUDIO)
        val seek = firstChunk(source) // its response: 3 segments
        receive(sabrStream, SEQUENCE + 100, SEQUENCE, 3)
        val out = ChunkHolder()
        source.getNextChunk(
            LoadingInfo.Builder().setPlaybackPositionUs(0).build(),
            0,
            listOf(seek),
            out
        ) // a seek's response says nothing: one by one
        assertEquals(3, factory.sources.size)
        receive(sabrStream, SEQUENCE + 100, SEQUENCE + 3, 3)

        source.getNextChunk(
            LoadingInfo.Builder().setPlaybackPositionUs(0).build(),
            0,
            listOf(seek, out.chunk as MediaChunk),
            ChunkHolder()
        )

        assertEquals(6, factory.sources.size)
        for (i in 0 until 3) { // the newest received is SEQUENCE + 5: SEQUENCE + 9, + 12 and + 15, each as if after the one before it
            val request = VideoPlaybackAbrRequest.ADAPTER.decode(opened(factory.sources[3 + i]).httpBody!!)
            assertEquals(SEQUENCE + 8 + 3 * i, request.buffered_ranges[0].start_segment_index)
        }
    }

    @Test
    fun aStreamWithLongerSegmentsIsntPrefetched() {
        val factory = RecordingFactory(RESPONSE)
        val manifest = liveManifest(5)
        val source = source(manifest)
        source.enableLivePrefetch(factory, null)
        val previous = firstChunk(source)
        receive(manifest.getSabrStream(C.TRACK_TYPE_AUDIO), SEQUENCE + 10)

        source.getNextChunk(LoadingInfo.Builder().setPlaybackPositionUs(0).build(), 0, listOf(previous), ChunkHolder())

        assertTrue(factory.sources.isEmpty())
    }

    @Test
    fun aSeekDropsWhatsAskedForAhead() {
        val factory = RecordingFactory(RESPONSE)
        val manifest = liveManifest(1)
        val source = source(manifest)
        source.enableLivePrefetch(factory, null)
        val previous = firstChunk(source)
        receive(manifest.getSabrStream(C.TRACK_TYPE_AUDIO), SEQUENCE + 10)
        source.getNextChunk(LoadingInfo.Builder().setPlaybackPositionUs(0).build(), 0, listOf(previous), ChunkHolder())
        assertEquals(3, factory.sources.size)

        val out = ChunkHolder()
        source.getNextChunk(LoadingInfo.Builder().setPlaybackPositionUs(0).build(), 0, emptyList(), out)

        assertFalse(out.chunk == null)
        assertEquals(3, factory.sources.size) // no more asked for: the stream is reset by the seek
    }

    /**
     * Which segment a live seek brings first isn't known before it comes: the three after it, the player's next one first, are asked
     * for as soon as its header is read, while its media still loads, not once the chunk is loaded (CQHM6BGP hMzTblhfTvc: a start
     * fetched the 2 s segments it needed one after another, at about a second each)
     */
    @Test
    fun theSegmentsAfterASeeksFirstAreAskedForAsItComes() {
        val factory = RecordingFactory(RESPONSE)
        val manifest = liveManifest(2)
        val source = source(manifest)
        source.enableLivePrefetch(factory, null)
        val seek = firstChunk(source)
        val loading = loadingDataSource(seek)
        loading.open(seek.dataSpec)
        loading.read(ByteArray(16), 0, 16)
        assertTrue(factory.sources.isEmpty()) // nothing came yet

        receive(manifest.getSabrStream(C.TRACK_TYPE_AUDIO), SEQUENCE + 10) // its first segment's header: SEQUENCE
        loading.read(ByteArray(16), 0, 16)
        loading.read(ByteArray(16), 0, 16)

        assertEquals(3, factory.sources.size) // once
        for (i in 0 until 3) { // SEQUENCE + 1, + 2 and + 3, each as if after the one before it
            val request = VideoPlaybackAbrRequest.ADAPTER.decode(opened(factory.sources[i]).httpBody!!)
            assertEquals(SEQUENCE + i, request.buffered_ranges[0].start_segment_index)
        }

        // The player's next request gets the one asked for ahead, and one more is asked for
        source.getNextChunk(LoadingInfo.Builder().setPlaybackPositionUs(0).build(), 0, listOf(seek), ChunkHolder())
        assertEquals(4, factory.sources.size)
    }

    /**
     * What the chunk loads from
     */
    private fun loadingDataSource(chunk: Chunk): DataSource {
        val field = Chunk::class.java.getDeclaredField("dataSource")
        field.isAccessible = true
        return field.get(chunk) as DataSource
    }

    /**
     * Its request, once the prefetch's thread opened it
     */
    private fun opened(source: RecordingDataSource): DataSpec {
        for (i in 0 until 200) {
            if (source.dataSpec != null) {
                break
            }
            Thread.sleep(10)
        }
        return source.dataSpec!!
    }

    private fun firstChunk(source: DefaultSabrChunkSource): MediaChunk {
        val out = ChunkHolder()
        source.getNextChunk(LoadingInfo.Builder().setPlaybackPositionUs(0).build(), 0, emptyList(), out)
        return out.chunk as MediaChunk
    }

    /**
     * The stream receives a live response: the format's metadata, the live metadata (its head), a segment
     */
    private fun receive(sabrStream: SabrStream, headSequenceNumber: Int) {
        receive(sabrStream, headSequenceNumber, SEQUENCE, 1)
    }

    /**
     * The stream receives a live response of several segments, a second each
     */
    private fun receive(sabrStream: SabrStream, headSequenceNumber: Int, firstSequence: Int, segments: Int) {
        val formatId = FormatId(itag = ITAG)
        val out = ByteArrayOutputStream()
        part(
            out,
            UMPPartId.FORMAT_INITIALIZATION_METADATA,
            FormatInitializationMetadata(
                format_id = formatId,
                mime_type = "audio/mp4; codecs=\"mp4a.40.2\""
            ).encode()
        )
        part(
            out,
            UMPPartId.LIVE_METADATA,
            LiveMetadata(
                head_sequence_number = headSequenceNumber,
                head_sequence_time_ms = START_MS + 30_000
            ).encode()
        )
        for (i in 0 until segments) {
            val sequence = firstSequence + i
            part(
                out,
                UMPPartId.MEDIA_HEADER,
                MediaHeader(
                    header_id = i,
                    itag = ITAG,
                    format_id = formatId,
                    sequence_number = sequence,
                    start_ms = START_MS + (sequence - SEQUENCE) * 1_000L
                ).encode()
            )
            part(out, UMPPartId.MEDIA, byteArrayOf(i.toByte(), 7, 7))
            part(out, UMPPartId.MEDIA_END, byteArrayOf(i.toByte()))
        }

        val input = SabrExtractorInput(sabrStream)
        input.init(FakeExtractorInput.Builder().setData(out.toByteArray()).build())
        val buffer = ByteArray(16)
        while (input.read(buffer, 0, buffer.size) != C.RESULT_END_OF_INPUT) {
            // the segment's media
        }
    }

    private fun part(out: ByteArrayOutputStream, partId: Int, payload: ByteArray) {
        out.write(partId)
        out.write(payload.size)
        out.write(payload)
    }

    private fun liveManifest(targetDurationSec: Int): SabrManifest {
        val audio = Format.Builder().setId(ITAG.toString()).setLabel(null).setContainerMimeType(MimeTypes.AUDIO_MP4)
            .setSampleMimeType(MimeTypes.AUDIO_AAC).setCodecs(null).setAverageBitrate(144_000).setChannelCount(2)
            .setSampleRate(44_100).setSelectionFlags(0).setRoleFlags(0).setLanguage("en").build()
        val representation = Representation.newInstance(
            audio,
            SABR_URL,
            SegmentTemplate(null, 1_000_000L, 0L, 0L, C.INDEX_UNSET.toLong(), targetDurationSec * 1_000_000L, null, null, UrlTemplate.compile(""))
        )
        val period = Period(
            "test",
            0,
            listOf(AdaptationSet(0, C.TRACK_TYPE_AUDIO, listOf(representation)))
        )
        return SabrManifest(
            C.TIME_UNSET, 48 * 60 * 60 * 1_000L, 1_500L, false,
            C.TIME_UNSET, C.TIME_UNSET, C.TIME_UNSET, C.TIME_UNSET,
            listOf(period), SABR_URL, "", null, "test",
            ClientInfo(), null, targetDurationSec
        )
    }

    private fun source(manifest: SabrManifest): DefaultSabrChunkSource {
        val adaptationSet = manifest.getPeriod(0).adaptationSets[0]
        return DefaultSabrChunkSource(
            object : LoaderErrorThrower {
                override fun maybeThrowError() {}
                override fun maybeThrowError(errorCode: Int) {}
            },
            manifest,
            0,
            intArrayOf(0),
            FixedTrackSelection(TrackGroup(adaptationSet.representations[0].format), 0),
            C.TRACK_TYPE_AUDIO,
            RecordingDataSource(ByteArray(0)),
            1
        )
    }

    private fun spec(): DataSpec = DataSpec(Uri.parse(SABR_URL))

    private fun readAll(dataSource: DataSource): ByteArray {
        dataSource.open(spec())
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(2)
        while (true) {
            val read = dataSource.read(buffer, 0, buffer.size)
            if (read == C.RESULT_END_OF_INPUT) {
                break
            }
            out.write(buffer, 0, read)
        }
        dataSource.close()
        return out.toByteArray()
    }

    /**
     * Its sources answer with the response, or fail for none
     */
    private class RecordingFactory(private val response: ByteArray?) : DataSource.Factory {
        val sources: MutableList<RecordingDataSource> = Collections.synchronizedList(ArrayList())

        override fun createDataSource(): DataSource {
            val source = RecordingDataSource(response)
            sources.add(source)
            return source
        }
    }

    private class RecordingDataSource(private val response: ByteArray?) : DataSource {
        @Volatile var opened = 0

        @Volatile var dataSpec: DataSpec? = null
        private var position = 0

        override fun addTransferListener(transferListener: TransferListener) {
        }

        override fun open(dataSpec: DataSpec): Long {
            this.dataSpec = dataSpec
            opened++
            val response = response ?: throw IOException("test")
            position = 0
            return response.size.toLong()
        }

        override fun read(buffer: ByteArray, offset: Int, readLength: Int): Int {
            val response = response
            if (response == null || position >= response.size) {
                return C.RESULT_END_OF_INPUT
            }
            val length = Math.min(readLength, response.size - position)
            System.arraycopy(response, position, buffer, offset, length)
            position += length
            return length
        }

        override fun getUri(): Uri? {
            // As a real one's once open: a chunk's StatsDataSource asks for it
            val dataSpec = this.dataSpec
            return dataSpec?.uri
        }

        override fun close() {
        }
    }

    private companion object {
        private const val SABR_URL = "https://rr1---sn-primary.googlevideo.com/videoplayback?source=yt_live_broadcast"
        private const val ITAG = 140
        private const val SEQUENCE = 423_104
        private const val START_MS = 423_098_967L
        private val RESPONSE = byteArrayOf(1, 2, 3, 4, 5)
    }
}
