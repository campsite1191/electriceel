package com.campsite1191.cove.media.youtubeapi.videoinfo.V2

import com.campsite1191.cove.TestJson
import com.campsite1191.cove.media.youtubeapi.videoinfo.V2.FetchStages.Stage
import com.campsite1191.cove.media.youtubeapi.videoinfo.models.VideoInfo

import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

import java.util.concurrent.atomic.AtomicLong

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue

/**
 * A player request's time was the server's, the network's and the parse's in one: a 0.4-3.1 s TV player request couldn't be told apart
 * (4A6ZHHRE, Q9Z128AF). The read of its response's body and its parse are stages of their own, under the request's (see
 * the JSON response converter's read).
 */
@RunWith(RobolectricTestRunner::class)
class PlayerRequestStagesTest {
    /**
     * Each read of the clock is 10 ms later: each stage has a time of its own
     */
    private val mNow = AtomicLong(1_000)

    @Before
    fun setUp() {
        FetchStages.resetForTesting { mNow.getAndAdd(10) }
    }

    @After
    fun tearDown() {
        FetchStages.resetForTesting(null)
    }

    @Test
    fun aResponsesBodyAndParseAreStagesOfItsRequest() {
        FetchStages.open(VIDEO_ID)
        val info: VideoInfo = try {
            FetchStages.time("request", null) { read(RESPONSE) }
        } finally {
            FetchStages.close()
        }

        assertNotNull(info)
        val stages: List<Stage> = FetchStages.take(VIDEO_ID)
        assertEquals(3, stages.size)
        val request = stages[0]
        val body = stages[1]
        val parse = stages[2]

        assertEquals("request", request.name)
        assertEquals("body", body.name)
        assertEquals("parse", parse.name)
        assertEquals(request.depth + 1, body.depth)
        assertEquals(request.depth + 1, parse.depth)
        // The body's size, read before the parse, both within the request. The parse says how long its document took.
        assertEquals("3 KB", body.detail)
        assertTrue(parse.detail, parse.detail!!.matches(Regex("document \\d+ ms")))
        assertTrue(body.endMs <= parse.startMs)
        assertTrue(request.startMs < body.startMs)
        assertTrue(parse.endMs < request.endMs)
    }

    /**
     * Up to six stages a request since its body and parse are: a fetch that asks all 11 clients (N888ND4C's geo block) went past 64, and
     * the stages dropped were the last to end, the fetch's own among them
     */
    @Test
    fun aFetchOfElevenClientsKeepsAllItsStages() {
        val fetch = FetchStages.open(VIDEO_ID)

        for (client in 0 until 11) {
            val attempt = FetchStages.begin("client$client attempt")
            FetchStages.mark("poToken", null)
            val request = FetchStages.begin("request")
            FetchStages.mark("body", "4 KB")
            FetchStages.mark("parse", null)
            request.end(null)
            FetchStages.mark("decipher", null)
            attempt.end("unplayable")
        }

        fetch.end(null)
        FetchStages.close()

        val stages = FetchStages.take(VIDEO_ID)
        assertEquals(11 * 6 + 1, stages.size)
        assertEquals("fetch", stages[0].name)
    }

    private fun read(json: String): VideoInfo = TestJson.readJson(VideoInfo::class.java, json)

    private companion object {
        const val VIDEO_ID = "requestStages1"
        /**
         * About 2.5 KB: its body's stage says "3 KB"
         */
        val RESPONSE = "{\"playabilityStatus\": {\"status\": \"OK\"}, \"videoDetails\": {\"videoId\": \"$VIDEO_ID" +
            "\", \"title\": \"${"a".repeat(2_400)}\", \"lengthSeconds\": \"212\"}}"
    }
}
