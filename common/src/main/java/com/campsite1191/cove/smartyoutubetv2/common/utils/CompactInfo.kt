package com.campsite1191.cove.smartyoutubetv2.common.utils

import android.text.SpannableStringBuilder
import android.text.TextUtils
import com.campsite1191.cove.smartyoutubetv2.common.app.models.data.Video
import java.text.ParsePosition
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.regex.Matcher
import java.util.regex.Pattern

/**
 * Shortens the info line of a short as it's shown (its card, the player): the views and the dates, and the channel handle goes.
 * Other videos keep YouTube's.<br></br>
 * "Channel • 1.2M views • 9 hours ago" becomes "Channel • 1.2M • 9h". A date becomes the age the same way
 * ("Published on Oct 7, 2026" becomes "2w"), a date to come the time left ("Premieres in 3d").<br></br>
 * Counts end in K (thousand), M (million) or B (billion). Ages end in s, min, h, d, w, m (months) or y.<br></br>
 * Only the English texts are known, like in OldVideoFilter, which reads the line as it's kept. Anything else is left as it is.
 */
class CompactInfo {
    companion object {
        private val DELIM = " " + Video.TERTIARY_TEXT_DELIM + " "

        // The marks that wrap mixed RTL and LTR text (see ServiceHelper.createInfo)
        private val BIDI_MARKS: Pattern = Pattern.compile("[\\u200E\\u200F\\u202A-\\u202E\\u2066-\\u2069]")
        private val LEADING_MARKS: Pattern = Pattern.compile("^" + BIDI_MARKS.pattern() + "+")
        private val TRAILING_MARKS: Pattern = Pattern.compile(BIDI_MARKS.pattern() + "+$")

        // What YouTube puts before a date, e.g. "Streamed live on". Other words before it make it a name (e.g. a channel).
        private const val PREFIXES = "published(?: on)?|uploaded(?: on)?|premiered|premieres|streamed(?: live)?(?: on)?|started streaming(?: on)?|scheduled for"

        // "1.2M views", "231,491 views", "1 view", "No views". YouTube might put a no-break space between the words.
        private val VIEWS: Pattern = Pattern.compile("(?i)(no|\\d{1,3}(?:,\\d{3})+|\\d+(?:\\.\\d+)?)[\\s\\u00A0]*([kmb])?[\\s\\u00A0]+views?")

        // "9 hours ago", "Streamed 2 days ago"
        private val AGO: Pattern = Pattern.compile("(?i)(?:($PREFIXES)[\\s\\u00A0]+)?(\\d{1,4})[\\s\\u00A0]+(second|minute|hour|day|week|month|year)s?[\\s\\u00A0]+ago")
        private val DATE_PREFIX: Pattern = Pattern.compile("(?i)$PREFIXES")

        // The prefix of the date of a live stream that ended ("Streamed 2 days ago", "Streamed live on Oct 6, 2026"), with the space after it
        private val STREAMED_PREFIX: Pattern = Pattern.compile("(?i)^streamed(?:[\\s\\u00A0]+live)?(?:[\\s\\u00A0]+on)?[\\s\\u00A0]+")

        // Every date has its year: a part without one isn't parsed (most aren't dates, e.g. the channel)
        private val YEAR: Pattern = Pattern.compile("\\d{4}")

        // The dates of YouTube ("Published on Oct 7, 2026", "Scheduled for Sep 24, 2020, 9:00 PM")
        private val YOUTUBE_DATES = arrayOf("MMM d, y, h:mm a", "MMM d, y")

        // The dates of the app (see DateHelper.toShortDate) in the language of the device, with or without the time
        private val APP_DATES = arrayOf("EEE MMM d y h:mm a", "EEE d MMM y H:mm", "EEE MMM d y", "EEE d MMM y")
        private const val SECOND_MS = 1_000L
        private const val MINUTE_MS = 60 * SECOND_MS
        private const val HOUR_MS = 60 * MINUTE_MS
        private const val DAY_MS = 24 * HOUR_MS

        // The same as OldVideoFilter's
        private const val DAYS_IN_WEEK = 7
        private const val DAYS_IN_MONTH = 30
        private const val DAYS_IN_YEAR = 365

        /**
         * A part of the line with its date prefix gone ("Published on Oct 7, 2026" becomes "Oct 7, 2026"):
         * the player's line shows the day alone
         */
        @JvmStatic
        fun withoutDatePrefix(part: String): String {
            val lower = part.lowercase(Locale.ROOT)

            for (prefix in arrayOf("published on ", "uploaded on ")) {
                if (lower.startsWith(prefix)) {
                    return part.substring(prefix.length)
                }
            }

            return part
        }

        @JvmStatic
        fun compact(info: CharSequence?): CharSequence? {
            return compact(info, System.currentTimeMillis())
        }

        /**
         * The part as its full age ("12 years ago", "Premieres in 3 days"), where [compact] gives the short one
         * ("12y"): the same dates and prefixes. A part that isn't a date is left as it is.
         */
        @JvmStatic
        fun fullAge(info: CharSequence?): CharSequence? {
            return fullAge(info, System.currentTimeMillis())
        }

        @JvmStatic
        fun fullAge(info: CharSequence?, nowMs: Long): CharSequence? {
            if (TextUtils.isEmpty(info)) {
                return info
            }

            val value = BIDI_MARKS.matcher(info.toString()).replaceAll("").trim()
            val date = parseDatePart(value) ?: return info

            return withPrefix(date.prefix, getFullAge(date.timeMs, nowMs))
        }

        /**
         * As YouTube's relative dates: "12 years ago", "in 3 days" (DateUtils shows the date itself past a week).
         */
        private fun getFullAge(timeMs: Long, nowMs: Long): String {
            val isFuture = timeMs > nowMs
            val ageMs = Math.abs(nowMs - timeMs)
            val age: String

            if (ageMs >= DAY_MS) {
                age = getDaysAgeFull(getDayDistance(timeMs, nowMs))
            } else if (ageMs >= HOUR_MS) {
                age = unit(ageMs / HOUR_MS, "hour")
            } else if (ageMs >= MINUTE_MS) {
                age = unit(ageMs / MINUTE_MS, "minute")
            } else {
                age = unit(ageMs / SECOND_MS, "second")
            }

            return if (isFuture) "in $age" else "$age ago"
        }

        private fun getDaysAgeFull(days: Long): String {
            if (days >= DAYS_IN_YEAR) {
                return unit(days / DAYS_IN_YEAR, "year")
            }

            if (days >= DAYS_IN_MONTH) {
                return unit(days / DAYS_IN_MONTH, "month")
            }

            if (days >= DAYS_IN_WEEK) {
                return unit(days / DAYS_IN_WEEK, "week")
            }

            return unit(days, "day")
        }

        private fun unit(count: Long, unit: String): String {
            return "$count $unit" + if (count == 1L) "" else "s"
        }

        /**
         * A part of the line is an age or a date (e.g. "9 hours ago", "Published on Oct 7, 2026")
         */
        @JvmStatic
        fun hasAge(info: CharSequence?): Boolean {
            if (TextUtils.isEmpty(info)) {
                return false
            }

            val text = info.toString()

            for (part in getParts(text)) {
                if (isAge(getValue(text, part))) {
                    return true
                }
            }

            return false
        }

        /**
         * A part of the line is the date of a live stream that ended (e.g. "Streamed 2 days ago", "Streamed live on Oct 6, 2026").
         * A name that starts with the word isn't one (e.g. a channel).
         */
        @JvmStatic
        fun isStreamed(info: CharSequence?): Boolean {
            return getStreamedPart(info) != null
        }

        /**
         * The line without the words that make the date a stream's ("Streamed 2 days ago" becomes "2 days ago"), for the "Streamed" marker
         * that says it instead (see VideoCardPresenter). The other parts keep their styles.
         */
        @JvmStatic
        fun removeStreamed(info: CharSequence?): CharSequence? {
            val part = getStreamedPart(info) ?: return info
            val text = info?.toString() ?: return info

            // The marks before it stay: a mark that starts the RTL text has its end in another part
            val start = part[0] + getMarks(text.substring(part[0], part[1]), true).length
            val prefix = STREAMED_PREFIX.matcher(text.substring(start, part[1]))

            if (!prefix.find()) {
                return info
            }

            return SpannableStringBuilder(info).delete(start, start + prefix.end())
        }

        /**
         * @return the start and the end of the first part that's the date of a live stream that ended, or null
         */
        private fun getStreamedPart(info: CharSequence?): IntArray? {
            if (TextUtils.isEmpty(info)) {
                return null
            }

            val text = info.toString()

            for (part in getParts(text)) {
                val value = getValue(text, part)

                if (STREAMED_PREFIX.matcher(value).find() && isAge(value)) {
                    return part
                }
            }

            return null
        }

        /**
         * The part without the marks around it
         */
        private fun getValue(text: String, part: IntArray): String {
            return BIDI_MARKS.matcher(text.substring(part[0], part[1])).replaceAll("").trim()
        }

        /**
         * An age or a date (e.g. "9 hours ago", "Published on Oct 7, 2026")
         */
        private fun isAge(value: String): Boolean {
            return AGO.matcher(value).matches() || compactDate(value, System.currentTimeMillis()) != null
        }

        /**
         * Each part of the line between the bullets is shortened by itself. The other parts keep their styles (e.g. a red LIVE).
         */
        @JvmStatic
        fun compact(info: CharSequence?, nowMs: Long): CharSequence? {
            if (TextUtils.isEmpty(info)) {
                return info
            }

            val text = info.toString()
            var result: SpannableStringBuilder? = null
            val parts = getParts(text)

            // From the end: a replaced part moves the ones after it
            for (i in parts.indices.reversed()) {
                val start = parts[i][0]
                val end = parts[i][1]
                val original = text.substring(start, end)
                val value = BIDI_MARKS.matcher(original).replaceAll("").trim()
                val part = if (isHandle(value)) "" else compactPart(value, nowMs)

                if (part == null) {
                    continue
                }

                val builder = result ?: SpannableStringBuilder(info).also { result = it }

                // The marks around it stay: a mark that starts the RTL text has its end in another part
                val leadingMarks = getMarks(original, true)
                val trailingMarks = getMarks(original, false)

                if (part.isEmpty()) {
                    // With the bullet before it, or after it when it's the first
                    builder.replace(
                        if (i > 0) start - DELIM.length else start,
                        if (i == 0) Math.min(end + DELIM.length, builder.length) else end,
                        leadingMarks + trailingMarks
                    )
                } else {
                    builder.replace(start, end, leadingMarks + part + trailingMarks)
                }
            }

            val compacted = result ?: return info

            // Marks alone (e.g. the line was a handle) show nothing: no bullet goes after a marker (see VideoCardPresenter)
            if (BIDI_MARKS.matcher(compacted).replaceAll("").trim().isEmpty()) {
                return ""
            }

            return compacted
        }

        /**
         * @return the marks that start (or end) the text
         */
        private fun getMarks(text: String, isStart: Boolean): String {
            val matcher: Matcher = (if (isStart) LEADING_MARKS else TRAILING_MARKS).matcher(text)

            return if (matcher.find()) matcher.group() else ""
        }

        /**
         * The channel handle (e.g. "@betterstack")
         */
        private fun isHandle(part: String): Boolean {
            return part.startsWith("@") && !part.contains(" ")
        }

        /**
         * @return the start and the end of each part between the bullets
         */
        private fun getParts(text: String): MutableList<IntArray> {
            val result: MutableList<IntArray> = ArrayList()
            var start = 0

            while (true) {
                val end = text.indexOf(DELIM, start)

                if (end == -1) {
                    result.add(intArrayOf(start, text.length))
                    return result
                }

                result.add(intArrayOf(start, end))
                start = end + DELIM.length
            }
        }

        /**
         * @return the short part or null when it's neither the views nor a date (or can't be read)
         */
        private fun compactPart(part: String, nowMs: Long): String? {
            val views = VIEWS.matcher(part)

            if (views.matches()) {
                return compactViews(views.group(1), views.group(2))
            }

            val ago = AGO.matcher(part)

            if (ago.matches()) {
                return withPrefix(ago.group(1), ago.group(2) + getUnit(ago.group(3)))
            }

            return compactDate(part, nowMs)
        }

        /**
         * YouTube's short count keeps its digits ("1.2M" stays), a full one is cut like YouTube's ("231,491" is "231K", "1,234,567" is "1.2M")
         */
        private fun compactViews(count: String, suffix: String?): String? {
            if ("no".equals(count, ignoreCase = true)) {
                return "0"
            }

            if (suffix != null) {
                return count + getCountSuffix(suffix)
            }

            val value: Long

            try {
                value = count.replace(",", "").toLong()
            } catch (e: NumberFormatException) { // e.g. a fraction without a suffix, or too long
                return null
            }

            if (value < 1_000) {
                return value.toString()
            }

            val suffixes = arrayOf("K", "M", "B")
            var index = 0
            var shortValue = value / 1_000.0

            while (shortValue >= 1_000 && index < suffixes.size - 1) {
                shortValue /= 1_000
                index++
            }

            // One decimal below ten (e.g. "1.2M"), cut not rounded
            val number = if (shortValue < 10) (Math.floor(shortValue * 10) / 10).toString() else shortValue.toLong().toString()

            return number.replace("\\.0$".toRegex(), "") + suffixes[index]
        }

        private fun getCountSuffix(suffix: String): String {
            return when (suffix.lowercase(Locale.US)) {
                "k" -> "K"
                "m" -> "M"
                else -> "B"
            }
        }

        private fun getUnit(unit: String): String {
            return when (unit.lowercase(Locale.US)) {
                "second" -> "s"
                "minute" -> "min"
                "hour" -> "h"
                "day" -> "d"
                "week" -> "w"
                "month" -> "m"
                else -> "y"
            }
        }

        /**
         * A date of YouTube after a known prefix or none (e.g. "Published on"), or a date of the app after any (e.g. "Premieres")
         */
        private fun compactDate(part: String, nowMs: Long): String? {
            val date = parseDatePart(part) ?: return null

            return withPrefix(date.prefix, getAge(date.timeMs, nowMs, date.hasTime))
        }

        /**
         * A date in the part, with its prefix and whether it tells the time
         */
        private class DatePart(val prefix: String?, val timeMs: Long, val hasTime: Boolean)

        /**
         * The date in the part: after a known prefix or none (e.g. "Published on"), or after any (e.g. "Premieres") when it's the app's
         */
        private fun parseDatePart(part: String): DatePart? {
            if (!YEAR.matcher(part).find()) {
                return null
            }

            var wordStart = 0

            while (wordStart != -1) {
                val date = part.substring(wordStart)
                val prefix = part.substring(0, wordStart).trim()
                var timeMs: Long? = if (prefix.isEmpty() || DATE_PREFIX.matcher(prefix).matches()) parseDate(date, YOUTUBE_DATES, Locale.US) else null

                if (timeMs == null) {
                    // The day of the week makes it the app's
                    timeMs = parseDate(date, APP_DATES, Locale.getDefault())
                }

                if (timeMs != null) {
                    return DatePart(prefix, timeMs, hasTime(date))
                }

                val space = part.indexOf(' ', wordStart)
                wordStart = if (space != -1) space + 1 else -1
            }

            return null
        }

        /**
         * @return the time (ms) when the whole text is a date in one of the patterns
         */
        private fun parseDate(text: String, patterns: Array<String>, locale: Locale): Long? {
            for (pattern in patterns) {
                val format = SimpleDateFormat(pattern, locale)
                format.isLenient = false
                val position = ParsePosition(0)
                val date: Date? = format.parse(text, position)

                if (date != null && position.index == text.length) {
                    return date.time
                }
            }

            return null
        }

        private fun hasTime(date: String): Boolean {
            return date.contains(":")
        }

        /**
         * @param hasTime a date alone counts in whole days. Today's counts from midnight (e.g. "9h" at 9 AM): its hour isn't known.
         * @return e.g. "9h" or "in 3d" for a date to come
         */
        @JvmStatic
        fun getAge(timeMs: Long, nowMs: Long, hasTime: Boolean): String {
            val isFuture = timeMs > nowMs
            val ageMs = Math.abs(nowMs - timeMs)
            val days = if (hasTime) -1L else getDayDistance(timeMs, nowMs)
            val age: String

            if (days > 0) {
                age = getDaysAge(days)
            } else if (ageMs >= DAY_MS) {
                age = getDaysAge(ageMs / DAY_MS)
            } else if (ageMs >= HOUR_MS) {
                age = "${ageMs / HOUR_MS}h"
            } else if (ageMs >= MINUTE_MS) {
                age = "${ageMs / MINUTE_MS}min"
            } else {
                age = "${ageMs / SECOND_MS}s"
            }

            return if (isFuture) "in $age" else age
        }

        private fun getDaysAge(days: Long): String {
            if (days >= DAYS_IN_YEAR) {
                return "${days / DAYS_IN_YEAR}y"
            }

            if (days >= DAYS_IN_MONTH) {
                return "${days / DAYS_IN_MONTH}m"
            }

            if (days >= DAYS_IN_WEEK) {
                return "${days / DAYS_IN_WEEK}w"
            }

            return "${days}d"
        }

        /**
         * Whole days between the two dates in the time zone of the device
         */
        private fun getDayDistance(timeMs: Long, nowMs: Long): Long {
            return Math.abs(getDayStartMs(nowMs) - getDayStartMs(timeMs)) / DAY_MS
        }

        private fun getDayStartMs(timeMs: Long): Long {
            val calendar = Calendar.getInstance()
            calendar.timeInMillis = timeMs
            calendar.set(Calendar.HOUR_OF_DAY, 0)
            calendar.set(Calendar.MINUTE, 0)
            calendar.set(Calendar.SECOND, 0)
            calendar.set(Calendar.MILLISECOND, 0)
            // The offset of the day: the clock change days are 23 or 25 hours long
            return calendar.timeInMillis + calendar.get(Calendar.ZONE_OFFSET) + calendar.get(Calendar.DST_OFFSET)
        }

        /**
         * "Published on" and "Uploaded on" go, the words that tell what happened stay without "on" or "for" ("Streamed 2d", "Scheduled in 3d")
         */
        private fun withPrefix(prefix: String?, age: String): String {
            if (prefix == null) {
                return age
            }

            val result = prefix.replace("(?i)^(published|uploaded)( on)?$".toRegex(), "")
                .replace("(?i)^streamed live".toRegex(), "Streamed")
                .replace("(?i)\\s+(on|for)$".toRegex(), "")
                .trim()

            return if (result.isEmpty()) age else "$result $age"
        }
    }
}
