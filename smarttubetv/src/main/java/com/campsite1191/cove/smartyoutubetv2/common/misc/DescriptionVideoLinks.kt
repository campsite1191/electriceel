package com.campsite1191.cove.smartyoutubetv2.common.misc

import java.util.concurrent.TimeUnit
import java.util.regex.Pattern

/**
 * The links of a video description to other YouTube videos (e.g. "Previous video: https://youtu.be/..." or the other parts of a
 * series), with the line each is on.
 */
class DescriptionVideoLinks private constructor() {
    /**
     * A video's address: youtube.com (or www., m., music.) /watch?v=, /shorts/, /live/, /embed/ or /v/, or youtu.be/, with or without
     * the scheme. Not a part of another address (e.g. notyoutube.com or example.com/youtu.be/...). The id is 11 characters, then the
     * rest of the address (e.g. its time).
     */
    class VideoLink(@JvmField val videoId: String, @JvmField val positionMs: Long, @JvmField val text: String)

    companion object {
        private val LINK = Pattern.compile(
            "(?<![\\w.@/-])(?:https?://)?(?:(?:www|m|music)\\.)?" +
                "(?:youtube\\.com/(?:watch/?\\?(?:[^\\s#]*?&)?v=|(?:shorts|live|embed|v)/)|youtu\\.be/)([\\w-]{11})(?![\\w-])\\S*",
            Pattern.CASE_INSENSITIVE
        )

        /**
         * The time of an address: t= (90, 90s, 1m30s, 1h2m3s) or start= (of an embed)
         */
        private val TIME = Pattern.compile("[?&#](?:t|start)=(?:(\\d{1,9})h)?(?:(\\d{1,9})m)?(?:(\\d{1,9})s?)?(?!\\w)")
        private val LINE_BREAK = Pattern.compile("\\r?\\n")

        /**
         * @param exceptVideoId the video of the description: its own links aren't another video's. Null: none left out.
         * @return each video link, in the order of the description: the same video at the same time once
         */
        @JvmStatic
        fun parse(description: String?, exceptVideoId: String?): List<VideoLink> {
            if (description.isNullOrEmpty()) {
                return emptyList()
            }

            val result = mutableListOf<VideoLink>()
            val added = HashSet<String>()
            // The latest line without an address since a blank line: the label of the lines of only a link under it
            var label: String? = null

            for (rawLine in LINE_BREAK.split(description)) {
                val line = rawLine.trim { it <= ' ' }

                if (line.isEmpty()) {
                    label = null
                    continue
                }

                val matcher = LINK.matcher(line)
                val videoIds = mutableListOf<String>()
                val positions = mutableListOf<Long>()
                val withoutLinks = StringBuilder()
                var end = 0

                while (matcher.find()) {
                    videoIds.add(matcher.group(1))
                    positions.add(positionMs(matcher.group()))
                    withoutLinks.append(line, end, matcher.start())
                    end = matcher.end()
                }

                if (videoIds.isEmpty()) {
                    // Not another link's (e.g. "Subscribe: https://youtube.com/@channel")
                    label = if (line.contains("://")) null else line
                    continue
                }

                withoutLinks.append(line, end, line.length)
                val text = if (label != null && !hasWords(withoutLinks)) label + " " + line else line

                for (i in videoIds.indices) {
                    val videoId = videoIds[i]
                    val positionMs = positions[i]

                    if (videoId != exceptVideoId && added.add(videoId + "@" + positionMs)) {
                        result.add(VideoLink(videoId, positionMs, text))
                    }
                }
            }

            return result
        }

        /**
         * @return -1 when the address has no time
         */
        private fun positionMs(link: String): Long {
            val matcher = TIME.matcher(link)

            while (matcher.find()) {
                if (matcher.group(1) == null && matcher.group(2) == null && matcher.group(3) == null) {
                    continue
                }

                return TimeUnit.HOURS.toMillis(toLong(matcher.group(1))) + TimeUnit.MINUTES.toMillis(toLong(matcher.group(2))) +
                    TimeUnit.SECONDS.toMillis(toLong(matcher.group(3)))
            }

            return -1L
        }

        private fun toLong(number: String?): Long {
            return number?.toLong() ?: 0L
        }

        /**
         * Not only signs (e.g. "->", "▶ ", " | ")
         */
        private fun hasWords(text: CharSequence): Boolean {
            var i = 0

            while (i < text.length) {
                val codePoint = Character.codePointAt(text, i)

                if (Character.isLetterOrDigit(codePoint)) {
                    return true
                }

                i += Character.charCount(codePoint)
            }

            return false
        }
    }
}
