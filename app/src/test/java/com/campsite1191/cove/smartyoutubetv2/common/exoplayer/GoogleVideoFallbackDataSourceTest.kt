package com.campsite1191.cove.playback.exoplayer

import android.net.Uri
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.HttpDataSource
import androidx.media3.datasource.HttpDataSource.HttpDataSourceException
import androidx.media3.datasource.HttpDataSource.InvalidResponseCodeException
import androidx.media3.datasource.TransferListener
import com.campsite1191.cove.media.sabr.GoogleVideoHosts
import com.campsite1191.cove.media.sabr.ValidatedNetwork
import java.io.IOException
import java.io.InterruptedIOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31])
class GoogleVideoFallbackDataSourceTest {
    private lateinit var upstream: FakeUpstream
    private lateinit var dataSource: DataSource

    @Before
    fun setUp() {
        GoogleVideoHosts.clearFailedNetworks()
        upstream = FakeUpstream()
        dataSource = GoogleVideoFallbackDataSource.wrap(DataSource.Factory { upstream }).createDataSource()
    }

    @After
    fun tearDown() {
        ValidatedNetwork.updateSupplier(null)
        Thread.interrupted() // clears it
    }

    @Test
    fun unreachableHostsAreLeftInTheLoadersAttempts() {
        upstream.fail(GIVEN_HOST, connectFailure(UnknownHostException()))
        upstream.fail(FALLBACK_HOST, connectFailure(UnknownHostException()))

        repeat(3) { openFailing(GIVEN) }

        open(GIVEN)

        assertEquals(hosts(GIVEN_HOST, GIVEN_HOST, FALLBACK_HOST, REDIRECTOR_HOST), upstream.hosts)
    }

    /**
     * A DASH segment ended for crawling (see CrawlCutDataSource): its rest is asked of the fallback host, as a SABR stream's moves to its
     * next host
     */
    @Test
    fun aCrawlCutLeavesTheHost() {
        upstream.failRead(
            GIVEN_HOST,
            HttpDataSourceException(
                CrawlCutException("crawled at 240 kbps ($GIVEN_HOST)"),
                EMPTY_SPEC,
                HttpDataSourceException.TYPE_READ
            )
        )
        open(GIVEN)

        try {
            dataSource.read(ByteArray(1), 0, 1)
            fail()
        } catch (expected: HttpDataSourceException) {
            // the error still reaches the loader, which tries the segment again from where it got to
        }

        dataSource.close()
        open(GIVEN)

        assertEquals(hosts(GIVEN_HOST, FALLBACK_HOST), upstream.hosts)
    }

    @Test
    fun readTimeoutLeavesTheHost() {
        upstream.failRead(
            GIVEN_HOST,
            HttpDataSourceException(SocketTimeoutException(), EMPTY_SPEC, HttpDataSourceException.TYPE_READ)
        )
        open(GIVEN)

        try {
            dataSource.read(ByteArray(1), 0, 1)
            fail()
        } catch (expected: HttpDataSourceException) {
            // the error still reaches the loader
        }

        dataSource.close()
        open(GIVEN)

        assertEquals(hosts(GIVEN_HOST, FALLBACK_HOST), upstream.hosts)
    }

    @Test
    fun otherReadFailuresAndHttpErrorsKeepTheHost() {
        upstream.failRead(
            GIVEN_HOST,
            HttpDataSourceException(IOException("reset"), EMPTY_SPEC, HttpDataSourceException.TYPE_READ)
        )
        open(GIVEN)

        try {
            dataSource.read(ByteArray(1), 0, 1)
            fail()
        } catch (expected: HttpDataSourceException) {
        }

        upstream.failRead(GIVEN_HOST, null)
        upstream.fail(GIVEN_HOST, InvalidResponseCodeException(403, null, null, emptyMap(), EMPTY_SPEC, byteArrayOf()))
        openFailing(GIVEN)
        openFailing(GIVEN)
        openFailing(GIVEN)

        assertEquals(hosts(GIVEN_HOST, GIVEN_HOST, GIVEN_HOST, GIVEN_HOST), upstream.hosts)
        assertFalse(GoogleVideoHosts.isNetworkFailed(GIVEN))
    }

    /**
     * Q8RKTFP7 #2-#4: a media server answered 503 for a video's audio, and was asked again. Its own failure: the next server at once.
     */
    @Test
    fun aServerErrorLeavesTheHost() {
        upstream.fail(GIVEN_HOST, InvalidResponseCodeException(503, null, null, emptyMap(), EMPTY_SPEC, byteArrayOf()))
        openFailing(GIVEN)

        open(GIVEN)

        assertEquals(hosts(GIVEN_HOST, FALLBACK_HOST), upstream.hosts)
    }

    @Test
    fun offlineFailuresKeepTheHostAndMarkNothing() {
        ValidatedNetwork.updateSupplier { false }
        upstream.fail(GIVEN_HOST, connectFailure(SocketTimeoutException()))

        openFailing(GIVEN)
        openFailing(GIVEN)
        openFailing(GIVEN)

        assertEquals(hosts(GIVEN_HOST, GIVEN_HOST, GIVEN_HOST), upstream.hosts)
        assertFalse(GoogleVideoHosts.isNetworkFailed(GIVEN))
    }

    @Test
    fun cancelledLoadsDontCount() {
        upstream.fail(GIVEN_HOST, connectFailure(InterruptedIOException()))
        openFailing(GIVEN)
        openFailing(GIVEN)

        Thread.currentThread().interrupt() // the loader cancels a load by interrupting its thread
        upstream.fail(GIVEN_HOST, connectFailure(SocketTimeoutException()))
        openFailing(GIVEN)
        Thread.interrupted()

        upstream.fail(GIVEN_HOST, null)
        open(GIVEN)

        assertEquals(hosts(GIVEN_HOST, GIVEN_HOST, GIVEN_HOST, GIVEN_HOST), upstream.hosts)
    }

    @Test
    fun postIsNeverSentToTheRedirector() {
        upstream.fail(GIVEN_HOST, connectFailure(UnknownHostException()))
        upstream.fail(FALLBACK_HOST, connectFailure(UnknownHostException()))
        val post = DataSpec.Builder()
            .setUri(Uri.parse(GIVEN))
            .setHttpMethod(DataSpec.HTTP_METHOD_POST)
            .setHttpBody(byteArrayOf(1))
            .setPosition(0)
            .setLength(-1L)
            .setFlags(0)
            .build()

        repeat(4) { openFailing(post) }

        assertEquals(hosts(GIVEN_HOST, GIVEN_HOST, FALLBACK_HOST, FALLBACK_HOST), upstream.hosts)
        assertEquals(DataSpec.HTTP_METHOD_POST, upstream.lastSpec!!.httpMethod)
    }

    @Test
    fun requestKeepsItsRangeAndHeaders() {
        upstream.fail(GIVEN_HOST, connectFailure(SocketTimeoutException()))
        openFailing(GIVEN)
        val headers = HashMap<String, String>()
        headers["X-Test"] = "1"
        val range = DataSpec.Builder()
            .setUri(Uri.parse(GIVEN))
            .setHttpMethod(DataSpec.HTTP_METHOD_GET)
            .setPosition(100L)
            .setLength(50L)
            .setKey("key")
            .setFlags(0)
            .setHttpRequestHeaders(headers)
            .build()

        try {
            dataSource.open(range)
        } catch (e: IOException) {
            throw AssertionError(e)
        }

        assertEquals(FALLBACK_HOST, upstream.lastSpec!!.uri.host)
        assertEquals(100L, upstream.lastSpec!!.position)
        assertEquals(50L, upstream.lastSpec!!.length)
        assertEquals("1", upstream.lastSpec!!.httpRequestHeaders["X-Test"])
    }

    private fun connectFailure(cause: IOException): HttpDataSourceException = HttpDataSourceException("Unable to connect", cause, EMPTY_SPEC, HttpDataSourceException.TYPE_OPEN)

    private fun hosts(vararg hosts: String): List<String> = hosts.toList()

    private fun open(url: String) {
        try {
            dataSource.open(DataSpec(Uri.parse(url)))
        } catch (e: IOException) {
            throw AssertionError(e)
        }
    }

    private fun openFailing(url: String) {
        openFailing(DataSpec(Uri.parse(url)))
    }

    private fun openFailing(dataSpec: DataSpec) {
        try {
            dataSource.open(dataSpec)
            fail("Expected a failure")
        } catch (expected: IOException) {
            // the error still reaches the loader
        }
    }

    private class FakeUpstream : DataSource {
        val hosts = ArrayList<String>()
        val openFailures = HashMap<String, IOException?>()
        val readFailures = HashMap<String, IOException?>()
        var lastSpec: DataSpec? = null

        fun fail(host: String, error: IOException?) {
            openFailures[host] = error
        }

        fun failRead(host: String, error: IOException?) {
            readFailures[host] = error
        }

        override fun addTransferListener(transferListener: TransferListener) {
        }

        override fun open(dataSpec: DataSpec): Long {
            lastSpec = dataSpec
            hosts.add(dataSpec.uri.host!!)
            val error = openFailures[dataSpec.uri.host!!]

            if (error != null) {
                throw error
            }

            return 1
        }

        override fun read(buffer: ByteArray, offset: Int, readLength: Int): Int {
            val error = readFailures[lastSpec!!.uri.host!!]

            if (error != null) {
                throw error
            }

            return 1
        }

        override fun getUri(): Uri? = lastSpec?.uri

        override fun close() {
        }
    }

    private companion object {
        private val EMPTY_SPEC = DataSpec(Uri.EMPTY)
        private const val GIVEN =
            "https://rr1---sn-given.googlevideo.com/videoplayback?itag=137&mn=sn-given%2Csn-second&fvip=3&sig=AB"
        private const val GIVEN_HOST = "rr1---sn-given.googlevideo.com"
        private const val FALLBACK_HOST = "r3---sn-second.googlevideo.com"
        private const val REDIRECTOR_HOST = "redirector.googlevideo.com"
    }
}
