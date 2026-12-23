package com.campsite1191.cove.util.helpers

import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.util.Locale

/**
 * Format variants:<br></br>
 * "dd.MM.yyyy HH:mm"<br></br>
 * "MM/dd/yyyy hh:mm a"<br></br>
 * "d MMM, y"<br></br>
 * Manual: https://jenkov.com/tutorials/java-internationalization/simpledateformat.html#pattern-syntax
 */
open class DateHelper {
    companion object {
        /**
         * Input example: "2022-09-11T23:39:38+00:00"
         */
        fun toUnixTimeMs(timestamp: String?): Long {
            return toInstant(timestamp)?.toEpochMilli() ?: 0L
        }

        private fun toInstant(timestamp: String?): Instant? {
            if (timestamp.isNullOrEmpty()) {
                return null
            }

            return try {
                when {
                    timestamp.contains('T') -> {
                        try {
                            OffsetDateTime.parse(timestamp).toInstant()
                        } catch (e: DateTimeParseException) {
                            LocalDateTime.parse(timestamp).toInstant(ZoneOffset.UTC)
                        }
                    }
                    else -> LocalDate.parse(timestamp).atStartOfDay(ZoneOffset.UTC).toInstant()
                }
            } catch (e: DateTimeParseException) {
                null
            }
        }

        fun getCurrentDateTimeShort(): String {
            return toShortDate(System.currentTimeMillis(), true, false, true)
        }

        fun getCurrentTimeShort(): String {
            return toShortDate(System.currentTimeMillis(), false, false, true)
        }

        fun getCurrentDateShort(): String {
            return toShortDate(System.currentTimeMillis(), true, false, false)
        }

        fun toShortTime(timeMs: Long): String {
            return toShortDate(timeMs, false, false, true)
        }

        fun toShortDate(timeMs: Long, showDate: Boolean, showYear: Boolean, showHours: Boolean): String {
            return toShortDate(Instant.ofEpochMilli(timeMs), showDate, showYear, showHours)
        }

        /**
         * Input example: "2022-09-11T23:39:38+00:00"
         */
        fun toShortDate(timestamp: String?, showDate: Boolean, showYear: Boolean, showHours: Boolean): String {
            return toShortDate(toInstant(timestamp), showDate, showYear, showHours)
        }

        private fun toShortDate(date: Instant?, showDate: Boolean, showYear: Boolean, showHours: Boolean): String {
            if (date == null) {
                return ""
            }

            val locale = Locale.getDefault()
            // 24-hour only: one format for every locale
            val pattern = listOf(
                if (showDate) "EEE d MMM" else "",
                if (showYear) "y" else "",
                if (showHours) "HH:mm" else ""
            ).filter { it.isNotEmpty() }.joinToString(" ")

            return DateTimeFormatter.ofPattern(pattern, locale).format(ZonedDateTime.ofInstant(date, ZoneId.systemDefault()))
        }

        /**
         * Example output: 20260428-015416
         */
        fun createTimestamp(): String {
            return DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss", Locale.US).format(LocalDateTime.now())
        }
    }
}
