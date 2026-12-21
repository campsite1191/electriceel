package com.campsite1191.cove.media.youtubeapi.formatbuilders.mpdbuilder

import android.util.Log
import com.campsite1191.cove.sharedutils.okhttp.OkHttpManager
import java.io.BufferedReader
import java.io.IOException
import java.io.Reader
import java.util.concurrent.Callable
import java.util.regex.Pattern

class YouTubeOtfSegmentParser(cached: Boolean) {
    companion object {
        private val TAG = YouTubeOtfSegmentParser::class.java.simpleName
        private val SEGMENT_PATTERN = Pattern.compile("Segment-Durations-Ms: (.*)")
        private val DIGIT_PATTERN = Pattern.compile("\\d+")
    }

    private val mCached: Boolean = cached
    private var mCachedSegments: List<OtfSegment>? = null
    private var mAlreadyParsed: Boolean = false

    fun parse(url: String?): List<OtfSegment>? {
        return parseInt(Callable { parseInt(url) })
    }

    fun parse(stream: Reader?): List<OtfSegment>? {
        return parseInt(Callable { parseInt(stream) })
    }

    fun parseInt(callable: Callable<List<OtfSegment>?>): List<OtfSegment>? {
        val result: List<OtfSegment>?

        try {
            if (mCached) {
                if (mCachedSegments == null && !mAlreadyParsed) {
                    mCachedSegments = callable.call()
                    mAlreadyParsed = true
                }

                result = mCachedSegments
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
            OkHttpManager.instance().doGetRequest(url).use { response ->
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
                val segmentPatternMatcher = SEGMENT_PATTERN.matcher(currentLine)
                if (segmentPatternMatcher.matches()) {
                    result = splitToSegments(segmentPatternMatcher.group(1))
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
                val segmentPatternMatcher = DIGIT_PATTERN.matcher(item)

                var findNum = 0
                val segment = OtfSegment()

                // example pattern: 5120(r=192)
                while (segmentPatternMatcher.find()) {
                    findNum++
                    if (findNum == 1) { // 5120
                        segment.setDuration(segmentPatternMatcher.group(0))
                        list.add(segment) // at least duration should be present
                    } else if (findNum == 2) { // 192
                        segment.setRepeatCount(segmentPatternMatcher.group(0))
                    } else {
                        break
                    }
                }
            }
        }

        return list
    }

    class OtfSegment {
        private var mDuration: String? = null
        private var mRepeatCount: String = "0"

        fun getDuration(): String? = mDuration

        fun getRepeatCount(): String = mRepeatCount

        fun setDuration(duration: String?) {
            mDuration = duration
        }

        fun setRepeatCount(repeatCount: String?) {
            mRepeatCount = repeatCount ?: "0"
        }
    }
}
