package com.campsite1191.cove.smartyoutubetv2.sabr.parser.misc

import androidx.media3.extractor.ExtractorInput
import com.campsite1191.cove.sharedutils.helpers.Helpers
import java.io.IOException

object Utils {
    @JvmStatic
    fun ticksToMs(timeTicks: Long, timescale: Long): Long {
        if (timeTicks == -1L || timescale == -1L) {
            return -1
        }

        return Math.ceil(timeTicks.toDouble() / timescale * 1_000).toLong()
    }

    @JvmStatic
    @Throws(IOException::class, InterruptedException::class)
    fun readExactBytes(input: ExtractorInput, length: Int): ByteArray {
        val result = ByteArray(length)
        input.readFully(result, 0, length)
        return result
    }

    @JvmStatic
    fun toLong(value: Int): Long {
        return Integer.toUnsignedLong(value)
    }

    @JvmStatic
    fun updateQuery(baseUrl: String?, key: String?, value: Any?): String? {
        if (baseUrl == null || key == null || value == null) return baseUrl
        val separator = if (baseUrl.contains("?")) "&" else "?"
        return baseUrl + separator + key + "=" + value
    }

    @JvmStatic
    fun parseHeight(displayName: String?): Int {
        if (displayName == null) {
            return 0
        }

        return if (Helpers.isNumeric(displayName)) Helpers.parseInt(displayName) else Helpers.parseInt(displayName.replace("p", ""))
    }
}
