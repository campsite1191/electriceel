package com.campsite1191.cove.playback.exoplayer

import android.net.Uri
import android.os.SystemClock
import androidx.media3.common.C
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.TransferListener
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaFormat
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaItemFormatInfo
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.lang.reflect.Proxy
import java.util.Collections
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executor
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicReference
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31])
class LiveSegmentPrefetcherTest {
    private val mNow = AtomicLong()
    private val mUpstream = FakeUpstream()

    @Before
    fun setUp() {
        LiveSegmentPrefetcher.clock = LiveSegmentPrefetcher.Clock { mNow.get() }
    }

    @After
    fun tearDown() {
        LiveSegmentPrefetcher.clock = LiveSegmentPrefetcher.Clock { SystemClock.elapsedRealtime() }
    }

    @Test
    fun nextSegmentsAreAskedForAheadAndRead() {
        val prefetcher = LiveSegmentPrefetcher(mUpstream, Executor { it.run() })
        val source = prefetcher.createDataSource()

        assertEquals("segment 10 of itag=140", readSegment(source, AUDIO, 10))
        assertEquals(listOf("140/10", "140/11", "140/12", "140/13"), mUpstream.requests())

        source.open(DataSpec(Uri.parse(segmentUrl(AUDIO, 11))))
        // Its response, as the player's listeners see it (see LoadEventInfo)
        assertEquals("100", source.getResponseHeaders().get("X-Head-Seqnum")!![0])
        assertEquals(segmentUrl(AUDIO, 11), source.getUri().toString())
        source.close()

        // 11 was read from the one asked for ahead, and the next one is asked for
        assertEquals(listOf("140/10", "140/11", "140/12", "140/13", "140/14"), mUpstream.requests())
        assertEquals("segment 12 of itag=140", readSegment(source, AUDIO, 12))
    }

    @Test
    fun segmentsPastTheHeadAreNotAskedForAhead() {
        mUpstream.head = 11
        val prefetcher = LiveSegmentPrefetcher(mUpstream, Executor { it.run() })

        readSegment(prefetcher.createDataSource(), AUDIO, 10)

        // Past the head the server holds the request until the segment exists (hang=1)
        assertEquals(listOf("140/10", "140/11"), mUpstream.requests())
    }

    @Test
    fun nothingIsAskedForAheadWithoutAKnownHead() {
        mUpstream.head = -1
        val prefetcher = LiveSegmentPrefetcher(mUpstream, Executor { it.run() })

        readSegment(prefetcher.createDataSource(), AUDIO, 10)

        assertEquals(Collections.singletonList("140/10"), mUpstream.requests())
    }

    @Test
    fun aSegmentThatFailedAheadIsAskedForAgain() {
        mUpstream.failOnce.add(11L)
        val prefetcher = LiveSegmentPrefetcher(mUpstream, Executor { it.run() })
        val source = prefetcher.createDataSource()

        readSegment(source, AUDIO, 10)

        assertEquals("segment 11 of itag=140", readSegment(source, AUDIO, 11))
        assertEquals(2, mUpstream.count("140/11"))
    }

    @Test
    fun aSegmentOfAnotherTrackIsNotRead() {
        val prefetcher = LiveSegmentPrefetcher(mUpstream, Executor { it.run() })

        readSegment(prefetcher.createDataSource(), AUDIO, 10)
        assertEquals("segment 11 of itag=299", readSegment(prefetcher.createDataSource(), VIDEO, 11))

        assertEquals(1, mUpstream.count("299/11"))
    }

    @Test
    fun notASegmentNumberIsPassedThrough() {
        val prefetcher = LiveSegmentPrefetcher(mUpstream, Executor { it.run() })
        val source = prefetcher.createDataSource()

        // The init segment: a byte range, no segment number
        source.open(DataSpec.Builder().setUri(Uri.parse(AUDIO)).setPosition(0).setLength(1000).build())
        source.close()
        // A byte range of a segment (a load resumed part way)
        source.open(DataSpec.Builder().setUri(Uri.parse(segmentUrl(AUDIO, 10))).setPosition(500).setLength(C.LENGTH_UNSET.toLong()).build())
        source.close()

        assertEquals(listOf("140/-", "140/10"), mUpstream.requests())
        assertEquals(0, prefetcher.getPendingCount())
    }

    @Test
    fun passedSegmentsAreDropped() {
        val prefetcher = LiveSegmentPrefetcher(mUpstream, Executor { it.run() })
        val source = prefetcher.createDataSource()

        readSegment(source, AUDIO, 10) // 11, 12, 13 ahead
        readSegment(source, AUDIO, 30) // seeked: 31, 32, 33 ahead

        assertEquals(3, prefetcher.getPendingCount())
        assertEquals((3 * "segment 31 of itag=140".length).toLong(), prefetcher.getKeptBytes())
    }

    @Test
    fun segmentsNotReadInTimeAreDropped() {
        val prefetcher = LiveSegmentPrefetcher(mUpstream, Executor { it.run() })

        readSegment(prefetcher.createDataSource(), VIDEO, 10) // the quality the player switched from
        mNow.addAndGet(21_000)
        readSegment(prefetcher.createDataSource(), AUDIO, 10)

        assertEquals("only the audio ones", 3, prefetcher.getPendingCount())
        assertEquals((3 * "segment 11 of itag=140".length).toLong(), prefetcher.getKeptBytes())
    }

    @Test
    fun thePlayerWaitsForASegmentBeingAskedForAhead() {
        val fetchStarted = CountDownLatch(1)
        val release = CountDownLatch(1)
        mUpstream.gate = Gate { sq ->
            if (sq == 11L) {
                fetchStarted.countDown()
                await(release)
            }
        }
        val threads = Executor { runnable -> Thread(runnable).start() }
        val prefetcher = LiveSegmentPrefetcher(mUpstream, threads)
        val source = prefetcher.createDataSource()

        readSegment(source, AUDIO, 10)
        assertTrue(fetchStarted.await(5, TimeUnit.SECONDS))

        val read = AtomicReference<String>()
        val player = Thread {
            try {
                read.set(readSegment(source, AUDIO, 11))
            } catch (e: IOException) {
                read.set(e.toString())
            }
        }
        player.start()
        Thread.sleep(200)
        assertTrue("waiting", player.isAlive)

        release.countDown()
        player.join(5_000)

        assertEquals("segment 11 of itag=140", read.get())
        assertEquals(1, mUpstream.count("140/11"))
    }

    @Test
    fun transferListenersHearTheSegmentsAskedForAhead() {
        val prefetcher = LiveSegmentPrefetcher(mUpstream, Executor { it.run() })
        val source = prefetcher.createDataSource()
        val listener = object : TransferListener {
            override fun onTransferInitializing(source: DataSource, dataSpec: DataSpec, isNetwork: Boolean) {
            }

            override fun onTransferStart(source: DataSource, dataSpec: DataSpec, isNetwork: Boolean) {
            }

            override fun onBytesTransferred(source: DataSource, dataSpec: DataSpec, isNetwork: Boolean, bytesTransferred: Int) {
            }

            override fun onTransferEnd(source: DataSource, dataSpec: DataSpec, isNetwork: Boolean) {
            }
        }
        source.addTransferListener(listener)

        readSegment(source, AUDIO, 10)

        assertEquals("the player's source and the 3 ahead", 4, mUpstream.listened.size)
        for (listeners in mUpstream.listened) {
            assertEquals(Collections.singletonList(listener), listeners)
        }
    }

    @Test
    fun onlyShortSegmentsNeedIt() {
        assertTrue("ultra low latency", LiveSegmentPrefetcher.isNeeded(1_000_000))
        assertTrue("low latency", LiveSegmentPrefetcher.isNeeded(2_000_000))
        assertFalse("normal", LiveSegmentPrefetcher.isNeeded(5_000_000))
        assertFalse("unknown", LiveSegmentPrefetcher.isNeeded(0))
        assertFalse("unknown", LiveSegmentPrefetcher.isNeeded(-1))
    }

    @Test
    fun anEndedStreamsSegmentsAreAskedForAheadWithoutAHead() {
        mUpstream.head = -1
        val prefetcher = LiveSegmentPrefetcher(mUpstream, Executor { it.run() }, 100)

        readSegment(prefetcher.createDataSource(), AUDIO, 10)

        assertEquals(listOf("140/10", "140/11", "140/12", "140/13"), mUpstream.requests())
    }

    @Test
    fun anEndedStreamsSegmentsPastItsLastOneAreNotAskedForAhead() {
        mUpstream.head = -1
        val prefetcher = LiveSegmentPrefetcher(mUpstream, Executor { it.run() }, 11)

        readSegment(prefetcher.createDataSource(), AUDIO, 10)

        assertEquals(listOf("140/10", "140/11"), mUpstream.requests())
    }

    @Test
    fun theHeadTheServerSaysIsAnEndedStreamsLastSegment() {
        mUpstream.head = 11
        // Its length said one more: rounded up to the second
        val prefetcher = LiveSegmentPrefetcher(mUpstream, Executor { it.run() }, 12)

        readSegment(prefetcher.createDataSource(), AUDIO, 10)

        assertEquals(listOf("140/10", "140/11"), mUpstream.requests())
    }

    @Test
    fun anEndedStreamWithShortSegmentsHasOne() {
        // X4GJ6ZKvUrI 6 h after it ended: post-live DVR, its formats' segments of 1 s
        val formatInfo = endedStream(1, 0)

        assertEquals(1_000_000, LiveSegmentPrefetcher.getEndedStreamSegmentDurationUs(formatInfo))
        assertEquals("sq 0 to 6693", 6693, LiveSegmentPrefetcher.getLastSeqNum(formatInfo, 1_000_000))
        assertNotNull(LiveSegmentPrefetcher.ofEndedStream(formatInfo, mUpstream))
    }

    @Test
    fun anEndedStreamsLastSegmentIsAfterItsStartOne() {
        assertEquals((9092 + 6693).toLong(), LiveSegmentPrefetcher.getLastSeqNum(endedStream(1, 9092), 1_000_000))
        assertEquals("1673.5 segments: the last one partly filled", 1673, LiveSegmentPrefetcher.getLastSeqNum(endedStream(4, 0), 4_000_000))
    }

    @Test
    fun anEndedStreamOfUnknownLengthHasNoLastSegment() {
        val formatInfo = proxy(
            MediaItemFormatInfo::class.java,
            map("getAdaptiveFormats" to Collections.singletonList(liveFormat("140", 1)))
        )

        assertEquals(-1, LiveSegmentPrefetcher.getLastSeqNum(formatInfo, 1_000_000))
        // Asked for ahead as far as the server says
        assertNotNull(LiveSegmentPrefetcher.ofEndedStream(formatInfo, mUpstream))
    }

    @Test
    fun anEndedStreamWithLongSegmentsHasNone() {
        val formatInfo = endedStream(5, 0)

        assertEquals(5_000_000, LiveSegmentPrefetcher.getEndedStreamSegmentDurationUs(formatInfo))
        assertNull(LiveSegmentPrefetcher.ofEndedStream(formatInfo, mUpstream))
    }

    @Test
    fun aLiveStreamHasNoneOfAnEndedStream() {
        val formatInfo = proxy(
            MediaItemFormatInfo::class.java,
            map(
                "isLive" to true,
                "getAdaptiveFormats" to Collections.singletonList(liveFormat("140", 1)),
                "getSegmentDurationUs" to 1_000_000
            )
        )

        assertEquals(0, LiveSegmentPrefetcher.getEndedStreamSegmentDurationUs(formatInfo))
        assertNull(LiveSegmentPrefetcher.ofEndedStream(formatInfo, mUpstream))
    }

    @Test
    fun aVideoHasNone() {
        // A processed one: its formats are asked for by byte range (indexRange), not by segment number
        val format = proxy(
            MediaFormat::class.java,
            map(
                "getITag" to "140",
                "getUrl" to "https://rr1---sn-example.googlevideo.com/videoplayback?itag=140",
                "getTargetDurationSec" to 1
            )
        )
        val formatInfo = proxy(
            MediaItemFormatInfo::class.java,
            map(
                "getAdaptiveFormats" to Collections.singletonList(format),
                "getMediaDurationMs" to 6_694_000L
            )
        )

        assertEquals(0, LiveSegmentPrefetcher.getEndedStreamSegmentDurationUs(formatInfo))
        assertNull(LiveSegmentPrefetcher.ofEndedStream(formatInfo, mUpstream))
    }

    /**
     * Of 6694 s (lengthSeconds, its formats have no approxDurationMs), not live
     */
    private fun endedStream(targetDurationSec: Int, startSegmentNum: Int): MediaItemFormatInfo =
        proxy(
            MediaItemFormatInfo::class.java,
            map(
                "isLiveContent" to true,
                "getLengthSeconds" to "6694",
                "getMediaDurationMs" to 6_694_000L,
                "getAdaptiveFormats" to listOf(liveFormat("248", targetDurationSec), liveFormat("140", targetDurationSec)),
                "getStartSegmentNum" to startSegmentNum
            )
        )

    private fun liveFormat(itag: String, targetDurationSec: Int): MediaFormat =
        proxy(
            MediaFormat::class.java,
            map(
                "getITag" to itag,
                "getUrl" to "https://rr1---sn-example.googlevideo.com/videoplayback?itag=$itag&source=yt_live_broadcast&live=1",
                "getTargetDurationSec" to targetDurationSec
            )
        )

    private fun map(vararg entries: Pair<String, Any?>): Map<String, Any?> = entries.toMap()

    /**
     * Answers the named getters, every other call gets the type's default
     */
    @Suppress("UNCHECKED_CAST")
    private fun <T> proxy(type: Class<T>, values: Map<String, Any?>): T =
        Proxy.newProxyInstance(type.classLoader, arrayOf(type)) { self, method, args ->
            when {
                values.containsKey(method.name) -> values[method.name]
                method.name == "hashCode" -> System.identityHashCode(self)
                method.name == "equals" -> self === args!![0]
                method.name == "toString" -> type.simpleName + values
                else -> when (method.returnType) {
                    Boolean::class.javaPrimitiveType -> false
                    Int::class.javaPrimitiveType -> 0
                    Long::class.javaPrimitiveType -> 0L
                    Float::class.javaPrimitiveType -> 0f
                    else -> null
                }
            }
        } as T

    private fun readSegment(source: DataSource, trackUrl: String, sq: Long): String {
        try {
            source.open(DataSpec(Uri.parse(segmentUrl(trackUrl, sq))))
            val out = ByteArrayOutputStream()
            val buffer = ByteArray(7) // smaller than a segment: read in parts
            var read = source.read(buffer, 0, buffer.size)
            while (read != C.RESULT_END_OF_INPUT) {
                out.write(buffer, 0, read)
                read = source.read(buffer, 0, buffer.size)
            }
            return out.toString("UTF-8")
        } finally {
            source.close()
        }
    }

    private fun segmentUrl(trackUrl: String, sq: Long): String = trackUrl + "&sq=" + sq

    private fun await(latch: CountDownLatch) {
        try {
            if (!latch.await(5, TimeUnit.SECONDS)) {
                fail("not released")
            }
        } catch (e: InterruptedException) {
            Thread.currentThread().interrupt()
        }
    }

    private fun interface Gate {
        fun onOpen(sq: Long)
    }

    /**
     * A googlevideo live track: a segment's bytes name it, and each response says the head
     */
    private class FakeUpstream : DataSource.Factory {
        private val requestLog: MutableList<String> = Collections.synchronizedList(ArrayList())
        val failOnce: MutableList<Long> = Collections.synchronizedList(ArrayList())
        val listened: MutableList<List<TransferListener>> = Collections.synchronizedList(ArrayList())

        @Volatile
        var head = 100L

        @Volatile
        var gate: Gate? = null

        fun requests(): List<String> = synchronized(requestLog) { ArrayList(requestLog) }

        fun record(request: String) {
            requestLog.add(request)
        }

        fun count(request: String): Int = Collections.frequency(requests(), request)

        override fun createDataSource(): DataSource = FakeSource(this)
    }

    private class FakeSource(private val upstream: FakeUpstream) : DataSource {
        private val listeners: MutableList<TransferListener> = ArrayList()
        private var data: ByteArray? = null
        private var position = 0
        private var uri: Uri? = null

        override fun addTransferListener(transferListener: TransferListener) {
            listeners.add(transferListener)
        }

        override fun open(dataSpec: DataSpec): Long {
            val sq = dataSpec.uri.getQueryParameter("sq")
            val itag = dataSpec.uri.getQueryParameter("itag")
            upstream.record(itag + "/" + (sq ?: "-"))
            if (sq != null) {
                upstream.listened.add(ArrayList(listeners))
            }
            val gate = upstream.gate
            if (gate != null && sq != null) {
                gate.onOpen(sq.toLong())
            }
            if (sq != null && upstream.failOnce.remove(sq.toLong())) {
                throw IOException("failed once: $sq")
            }
            uri = dataSpec.uri
            val bytes = ("segment " + (sq ?: "init") + " of itag=" + itag).toByteArray(Charsets.UTF_8)
            data = bytes
            position = dataSpec.position.toInt()
            return (bytes.size - position).toLong()
        }

        override fun read(buffer: ByteArray, offset: Int, readLength: Int): Int {
            val data = data!!
            if (position >= data.size) {
                return C.RESULT_END_OF_INPUT
            }
            val count = minOf(readLength, data.size - position)
            System.arraycopy(data, position, buffer, offset, count)
            position += count
            return count
        }

        override fun getUri(): Uri? = uri

        override fun getResponseHeaders(): Map<String, List<String>> {
            val headers = HashMap<String, List<String>>()
            if (upstream.head >= 0) {
                headers["X-Head-Seqnum"] = Collections.singletonList(upstream.head.toString())
            }
            return headers
        }

        override fun close() {
            data = null
        }
    }

    private companion object {
        private const val AUDIO = "https://rr1---sn-example.googlevideo.com/videoplayback?itag=140&live=1&hang=1"
        private const val VIDEO = "https://rr1---sn-example.googlevideo.com/videoplayback?itag=299&live=1&hang=1"
    }
}
