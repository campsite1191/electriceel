package com.campsite1191.cove.playback.exoplayer

import androidx.media3.common.C
import androidx.media3.exoplayer.dash.manifest.AdaptationSet
import androidx.media3.exoplayer.dash.manifest.DashManifest
import androidx.media3.exoplayer.dash.manifest.RangedUri
import androidx.media3.exoplayer.dash.manifest.Representation
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaFormat
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaItemFormatInfo
import com.campsite1191.cove.playback.exoplayer.dash.YouTubeDashManifestFactory
import java.lang.reflect.Proxy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * A live format has no init range: its URL alone is answered with the newest whole segment, loaded as the init before the first
 * segment played (E3RZYG50: 3.2 MB and 1.7 s of a 4K start). Its segments start with their init.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31])
class LiveSegmentInitTest {

    @Test
    fun liveFormatsWithoutAnInitRange_haveNoInitSegment() {
        val manifest = parse(
            format("299", "video/mp4; codecs=\"avc1.64002a\"", null),
            format("140", "audio/mp4; codecs=\"mp4a.40.2\"", null)
        )

        val representations = representationsOf(manifest)
        assertEquals(2, representations.size)

        for (representation in representations) {
            assertNull(representation.format.id, representation.initializationUri)
        }
    }

    @Test
    fun aLiveFormatWithAnInitRange_keepsIt() {
        val representation = representationsOf(parse(format("140", "audio/mp4; codecs=\"mp4a.40.2\"", "0-631")))[0]

        val init = representation.initializationUri
        assertNotNull(init)
        assertEquals(0L, init!!.start)
        assertEquals(632L, init.length)
        assertEquals(LIVE_URL + "140", init.resolveUriString(representation.baseUrls[0].url))
    }

    @Test
    fun videoFormatCarriesColorInfo() {
        val hdr = representationsOf(parse(format("337", "video/webm; codecs=\"vp9.2\"", null)))[0]
        val sdr = representationsOf(parse(format("248", "video/webm; codecs=\"vp9\"", null)))[0]

        assertEquals(C.COLOR_SPACE_BT2020, hdr.format.colorInfo!!.colorSpace)
        assertEquals(C.COLOR_TRANSFER_ST2084, hdr.format.colorInfo!!.colorTransfer)
        assertEquals(10, hdr.format.colorInfo!!.lumaBitdepth)
        assertEquals(C.COLOR_SPACE_BT709, sdr.format.colorInfo!!.colorSpace)
        assertEquals(C.COLOR_TRANSFER_SDR, sdr.format.colorInfo!!.colorTransfer)
    }

    private companion object {
        private const val LIVE_URL = "https://rr1---sn-test.googlevideo.com/videoplayback?source=yt_live_broadcast&live=1&itag="

        private fun parse(vararg formats: MediaFormat): DashManifest =
            YouTubeDashManifestFactory().create(
                proxy(
                    MediaItemFormatInfo::class.java,
                    map(
                        "getVideoId" to "1YXN4bsps9Y",
                        "getLengthSeconds" to "0",
                        "isLive" to true,
                        "getAdaptiveFormats" to formats.toList(),
                        "getSegmentDurationUs" to 5_000_000,
                        "getStartSegmentNum" to 9092
                    )
                )
            )

        private fun representationsOf(manifest: DashManifest): List<Representation> {
            val result = ArrayList<Representation>()

            for (set in manifest.getPeriod(0).adaptationSets) {
                result.addAll(set.representations)
            }

            return result
        }

        private fun format(itag: String, mimeType: String, init: String?): MediaFormat =
            proxy(
                MediaFormat::class.java,
                map(
                    "getITag" to itag,
                    "getMimeType" to mimeType,
                    "getUrl" to LIVE_URL + itag,
                    "getBitrate" to "144000",
                    "getInit" to init,
                    "getTargetDurationSec" to 5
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
    }
}
