package com.campsite1191.cove.smartyoutubetv2.common.exoplayer.other

import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.util.regex.Pattern
import kotlin.math.max
import kotlin.math.min

/**
 * Finds when the words YouTube's automatic captions censor are said, from the captions in json3 format.<br></br>
 * The automatic captions time each word on its own and show a censored one as "[ __ ]" (with no-break spaces).
 * The formats the player shows (TTML, WebVTT) only time whole lines, which last seconds.
 */
object CensoredWords {
    const val CAPTION_FORMAT = "json3"
    private val MARKER: Pattern = Pattern.compile("\\[[\\s\\u00A0]*__[\\s\\u00A0]*]")

    // The times are where the speech recognition put the words, which is a little off at times
    @JvmField
    val LEAD_MS = 150L

    @JvmField
    val TRAIL_MS = 100L

    // A word ends where the next one starts. Before a pause that's seconds later.
    @JvmField
    val MAX_WORD_MS = 1_000L

    class Range(
        @JvmField val startMs: Long,
        @JvmField val endMs: Long
    ) {
        fun contains(positionMs: Long): Boolean = positionMs >= startMs && positionMs < endMs

        override fun toString(): String = "$startMs-$endMs"
    }

    /**
     * @return the ranges to mute, sorted and not overlapping. Empty when nothing is censored.
     */
    @JvmStatic
    @Throws(JSONException::class)
    fun findRanges(json3: String): List<Range> {
        val words = ArrayList<Range>()
        val events = JSONObject(json3).optJSONArray("events") ?: return words

        for (i in 0 until events.length()) {
            val event = events.optJSONObject(i) ?: continue
            val segs = event.optJSONArray("segs") ?: continue

            val lineStartMs = event.optLong("tStartMs")
            val lineEndMs = lineStartMs + event.optLong("dDurationMs")

            for (j in 0 until segs.length()) {
                val seg = segs.optJSONObject(j)

                if (seg == null || !MARKER.matcher(seg.optString("utf8")).find()) {
                    continue
                }

                val startMs = lineStartMs + seg.optLong("tOffsetMs")
                val next = segs.optJSONObject(j + 1)
                val endMs = if (next != null) lineStartMs + next.optLong("tOffsetMs") else lineEndMs

                words.add(
                    Range(
                        max(0, startMs - LEAD_MS),
                        min(max(endMs, startMs), startMs + MAX_WORD_MS) + TRAIL_MS
                    )
                )
            }
        }

        return merge(words)
    }

    private fun merge(ranges: List<Range>): List<Range> {
        val sorted = ranges.sortedBy { it.startMs }
        val result = ArrayList<Range>()

        for (range in sorted) {
            val last = if (result.isEmpty()) null else result[result.size - 1]

            if (last != null && range.startMs <= last.endMs) {
                result[result.size - 1] = Range(last.startMs, max(last.endMs, range.endMs))
            } else {
                result.add(range)
            }
        }

        return result
    }
}
