package com.campsite1191.cove.media.sabr.parser.misc

import androidx.media3.extractor.ExtractorInput
import com.campsite1191.cove.util.helpers.Helpers
import java.io.IOException
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

object Utils {
        fun ticksToMs(timeTicks: Long, timescale: Long): Long {
        if (timeTicks == -1L || timescale == -1L) {
            return -1
        }

        return Math.ceil(timeTicks.toDouble() / timescale * 1_000).toLong()
    }

        @Throws(IOException::class, InterruptedException::class)
    fun readExactBytes(input: ExtractorInput, length: Int): ByteArray {
        val result = ByteArray(length)
        input.readFully(result, 0, length)
        return result
    }

        fun toLong(value: Int): Long {
        return Integer.toUnsignedLong(value)
    }

        fun updateQuery(baseUrl: String?, key: String?, value: Any?): String? {
        if (baseUrl == null || key == null || value == null) return baseUrl
        return baseUrl.toHttpUrlOrNull()?.newBuilder()?.setQueryParameter(key, value.toString())?.build()?.toString() ?: baseUrl
    }

        fun parseHeight(displayName: String?): Int {
        if (displayName == null) {
            return 0
        }

        return if (Helpers.isNumeric(displayName)) Helpers.parseInt(displayName) else Helpers.parseInt(displayName.replace("p", ""))
    }
}
