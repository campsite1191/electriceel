package com.campsite1191.cove.manager

import java.util.concurrent.TimeUnit

/**
 * The time codes of a video description, a line each (e.g. "0:00 Intro" of a tracklist or a list of highlights). YouTube makes
 * chapters of them only when they start at 0:00, there are three or more and each is ten seconds long or more: these are all of
 * them.
 */
class DescriptionTimestamps private constructor() {
    class Timestamp(
        val positionMs: Long,
        /**
         * The line it's on, as written
         */
        val text: String
    )

    companion object {
        /**
         * H:MM:SS or M:SS (MM:SS), not a part of a longer number or time code: not 16:9, 1:2:3:4, 3.5:00 or 12:30pm
         */
        private val TIME_CODE = Regex("(?<![\\w:.])(?:(\\d{1,2}):)?(\\d{1,2}):(\\d{2})(?![\\w:])")
        private val LINE_BREAK = Regex("\\r?\\n")

        /**
         * @param durationMs the video's length: the time codes past it aren't the video's (e.g. a time of day). Unknown (0 or less): all of
         *                   them.
         * @return the first time code of each line that has one, in the order of the description
         */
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
            for (match in TIME_CODE.findAll(line)) {
                val hoursGroup = match.groups[1]?.value
                val hasHours = hoursGroup != null
                val hours = hoursGroup?.toInt() ?: 0
                val minutes = match.groupValues[2].toInt()
                val seconds = match.groupValues[3].toInt()

                if (seconds > 59 || (hasHours && minutes > 59)) {
                    continue
                }

                return TimeUnit.HOURS.toMillis(hours.toLong()) + TimeUnit.MINUTES.toMillis(minutes.toLong()) + TimeUnit.SECONDS.toMillis(seconds.toLong())
            }

            return -1L
        }
    }
}
