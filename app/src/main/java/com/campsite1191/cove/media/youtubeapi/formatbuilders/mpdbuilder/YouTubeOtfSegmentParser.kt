package com.campsite1191.cove.media.youtubeapi.formatbuilders.mpdbuilder

import android.util.Log
import com.campsite1191.cove.util.okhttp.OkHttpManager
import java.io.BufferedReader
import java.io.IOException
import java.io.Reader
import java.util.concurrent.Callable

class YouTubeOtfSegmentParser(cached: Boolean) {
    companion object {
        private val TAG = YouTubeOtfSegmentParser::class.java.simpleName
        private val SEGMENT_PATTERN = Regex("Segment-Durations-Ms: (.*)")
        private val DIGIT_PATTERN = Regex("\\d+")
    }

    private val cachedValue: Boolean = cached
    private var cachedSegments: List<OtfSegment>? = null
    private var alreadyParsed: Boolean = false

    fun parse(url: String?): List<OtfSegment>? = parseInt(Callable { parseInt(url) })

    fun parse(stream: Reader?): List<OtfSegment>? = parseInt(Callable { parseInt(stream) })

    fun parseInt(callable: Callable<List<OtfSegment>?>): List<OtfSegment>? {
        val result: List<OtfSegment>?

        try {
            if (cachedValue) {
                if (cachedSegments == null && !alreadyParsed) {
                    cachedSegments = callable.call()
                    alreadyParsed = true
                }

                result = cachedSegments
            } else {
                result = callable.call()
            }
        } catch (e: Exception) {
            Log.e(TAG, e.message ?: "null")
            e.printStackTrace()
            return null
        }

        return result
    }

    private fun parseInt(url: String?): List<OtfSegment>? {
        var result: List<OtfSegment>? = null

        if (url != null) {
            OkHttpManager.instance.doGetRequest(url).use { response ->
                val body = response.body

                if (body != null) {
                    result = parseInt(body.charStream())
                } else {
                    Log.e(TAG, "Can't parse url $url. Response is $response")
                }
            }
        } else {
            Log.e(TAG, "Can't parse url. Url is empty.")
        }

        return result
    }

    private fun parseInt(stream: Reader?): List<OtfSegment>? {
        var result: List<OtfSegment>? = null

        val bufferedReader = BufferedReader(stream)

        try {
            var currentLine = bufferedReader.readLine()
            while (currentLine != null) {
                val segmentMatch = SEGMENT_PATTERN.matchEntire(currentLine)
                if (segmentMatch != null) {
                    result = splitToSegments(segmentMatch.groups[1]?.value)
                    break
                }
                currentLine = bufferedReader.readLine()
            }
        } catch (e: IOException) {
            Log.e(TAG, e.message ?: "null")
            e.printStackTrace()
        }

        return result
    }

    /**
     * RegEx test: https://www.freeformatter.com/java-regex-tester.html#ad-output
     */
    private fun splitToSegments(rawString: String?): List<OtfSegment> {
        // Segment-Durations-Ms: 5120(r=192),5700,

        val list = ArrayList<OtfSegment>()

        if (rawString != null) {
            val split = rawString.split(",")
            // Sample to match: '5120(r=192)' or '5120'
            for (item in split) {
                val matches = DIGIT_PATTERN.findAll(item).take(2).toList()
                val segment = OtfSegment()

                // example pattern: 5120(r=192)
                if (matches.isNotEmpty()) { // 5120
                    segment.applyDuration(matches[0].value)
                    list.add(segment) // at least duration should be present
                }
                if (matches.size > 1) { // 192
                    segment.updateRepeatCount(matches[1].value)
                }
            }
        }

        return list
    }

    class OtfSegment {
        private var durationValue: String? = null
        private var repeatCountValue: String = "0"

        val duration: String? get() = durationValue

        val repeatCount: String get() = repeatCountValue

        fun applyDuration(duration: String?) {
            durationValue = duration
        }

        fun updateRepeatCount(repeatCount: String?) {
            repeatCountValue = repeatCount ?: "0"
        }
    }
}
