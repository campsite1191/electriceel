package com.campsite1191.cove.smartyoutubetv2.common.misc

import java.util.concurrent.TimeUnit
import java.util.regex.Pattern

/**
 * The time codes of a video description, a line each (e.g. "0:00 Intro" of a tracklist or a list of highlights). YouTube makes
 * chapters of them only when they start at 0:00, there are three or more and each is ten seconds long or more: these are all of
 * them.
 */
class DescriptionTimestamps private constructor() {
    class Timestamp(
        @JvmField val positionMs: Long,
        /**
         * The line it's on, as written
         */
        @JvmField val text: String
    )

    companion object {
        /**
         * H:MM:SS or M:SS (MM:SS), not a part of a longer number or time code: not 16:9, 1:2:3:4, 3.5:00 or 12:30pm
         */
        private val TIME_CODE = Pattern.compile("(?<![\\w:.])(?:(\\d{1,2}):)?(\\d{1,2}):(\\d{2})(?![\\w:])")
        private val LINE_BREAK = Pattern.compile("\\r?\\n")

        /**
         * @param durationMs the video's length: the time codes past it aren't the video's (e.g. a time of day). Unknown (0 or less): all of
         *                   them.
         * @return the first time code of each line that has one, in the order of the description
         */
        @JvmStatic
        fun parse(description: String?, durationMs: Long): List<Timestamp> {
            if (description == null || description.isEmpty()) {
                return emptyList()
            }

            val result = ArrayList<Timestamp>()

            for (line in LINE_BREAK.split(description)) {
                val positionMs = firstPositionMs(line)

                if (positionMs == -1L || (durationMs > 0 && positionMs > durationMs)) {
                    continue
                }

                result.add(Timestamp(positionMs, line.trim { it <= ' ' }))
            }

            return result
        }

        /**
         * @return the one playing at the position: the latest that starts at it or before, or null before them all
         */
        @JvmStatic
        fun current(timestamps: List<Timestamp>, positionMs: Long): Timestamp? {
            var result: Timestamp? = null

            for (timestamp in timestamps) {
                if (timestamp.positionMs <= positionMs && (result == null || timestamp.positionMs > result.positionMs)) {
                    result = timestamp
                }
            }

            return result
        }

        private fun firstPositionMs(line: String): Long {
            val matcher = TIME_CODE.matcher(line)

            while (matcher.find()) {
                val hoursGroup = matcher.group(1)
                val hasHours = hoursGroup != null
                val hours = hoursGroup?.toInt() ?: 0
                val minutes = matcher.group(2).toInt()
                val seconds = matcher.group(3).toInt()

                if (seconds > 59 || (hasHours && minutes > 59)) {
                    continue
                }

                return TimeUnit.HOURS.toMillis(hours.toLong()) + TimeUnit.MINUTES.toMillis(minutes.toLong()) + TimeUnit.SECONDS.toMillis(seconds.toLong())
            }

            return -1L
        }
    }
}
