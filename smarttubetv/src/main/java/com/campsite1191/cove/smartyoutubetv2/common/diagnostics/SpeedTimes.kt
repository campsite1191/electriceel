package com.campsite1191.cove.smartyoutubetv2.common.diagnostics

import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.util.LinkedHashMap

/**
 * How long something played at each playback speed (see PlaybackSpeed), in the order each speed was first played at
 */
internal class SpeedTimes {
    private val playedMs = LinkedHashMap<Float, Long>()

    /**
     * Played this long at the speed
     */
    fun add(speed: Float, playedMs: Long) {
        if (playedMs <= 0) {
            return
        }

        val before = this.playedMs[speed]
        this.playedMs[speed] = if (before != null) before + playedMs else playedMs
    }

    /**
     * [{"speed": 1.5, "playedMs": 61000}, …], with the time still going on at the current speed (see PlaybackSpeed#get)
     *
     * @param goingOnMs played since the last time added, 0 when it doesn't play
     */
    @Throws(JSONException::class)
    fun toJson(goingOnMs: Long): JSONArray {
        val playedMs = LinkedHashMap(this.playedMs)

        if (goingOnMs > 0) {
            val speed = PlaybackSpeed.get()
            val before = playedMs[speed]
            playedMs[speed] = if (before != null) before + goingOnMs else goingOnMs
        }

        val result = JSONArray()

        for ((speed, ms) in playedMs) {
            val item = JSONObject()
            // A float's double is 1.100000023841858 for 1.1: its own decimal form
            item.put("speed", java.lang.Double.parseDouble(java.lang.Float.toString(speed)))
            item.put("playedMs", ms.toLong())
            result.put(item)
        }

        return result
    }
}
