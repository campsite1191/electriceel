package com.liskovsoft.sharedutils.helpers

import android.os.Build

import com.liskovsoft.sharedutils.prefs.GlobalPreferences

import java.text.ParseException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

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
         * Input example: "2022-09-11T23:39:38+00:00"<br></br>
         * https://stackoverflow.com/questions/2597083/illegal-pattern-character-t-when-parsing-a-date-string-to-java-util-date<br></br>
         * https://stackoverflow.com/questions/7681782/simpledateformat-unparseable-date-exception
         */
        @JvmStatic
        fun toUnixTimeMs(timestamp: String?): Long {
            if (timestamp == null || timestamp.isEmpty()) {
                return 0L
            }

            // Unknown pattern character 'X'
            val supportXPattern = Build.VERSION.SDK_INT > 23
            val longPattern = "yyyy-MM-dd'T'HH:mm:ss" + (if (timestamp.contains("+") && supportXPattern) "X" else "")
            val shortPattern = "yyyy-MM-dd"
            val format = SimpleDateFormat(if (timestamp.contains("T")) longPattern else shortPattern, Locale.US)
            format.timeZone = TimeZone.getTimeZone("UTC")
            var date: Date? = null
            try {
                date = format.parse(timestamp)
            } catch (e: ParseException) {
                e.printStackTrace()
            }
            return date?.time ?: 0L
        }

        /**
         * Input example: "2022-09-11T23:39:38+00:00"<br></br>
         * https://stackoverflow.com/questions/2597083/illegal-pattern-character-t-when-parsing-a-date-string-to-java-util-date<br></br>
         * https://stackoverflow.com/questions/7681782/simpledateformat-unparseable-date-exception
         */
        @JvmStatic
        private fun toDate(timestamp: String?): Date? {
            if (timestamp == null || timestamp.isEmpty()) {
                return null
            }

            // Unknown pattern character 'X'
            val supportXPattern = Build.VERSION.SDK_INT > 23
            val longPattern = "yyyy-MM-dd'T'HH:mm:ss" + (if (timestamp.contains("+") && supportXPattern) "X" else "")
            val shortPattern = "yyyy-MM-dd"
            val format = SimpleDateFormat(if (timestamp.contains("T")) longPattern else shortPattern, Locale.US)
            format.timeZone = TimeZone.getTimeZone("UTC")
            var date: Date? = null
            try {
                date = format.parse(timestamp)
            } catch (e: ParseException) {
                e.printStackTrace()
            }
            return date
        }

        @JvmStatic
        fun getCurrentDateTimeShort(): String {
            return toShortDate(System.currentTimeMillis(), true, false, true)
        }

        @JvmStatic
        fun getCurrentTimeShort(): String {
            return toShortDate(System.currentTimeMillis(), false, false, true)
        }

        @JvmStatic
        fun getCurrentDateShort(): String {
            return toShortDate(System.currentTimeMillis(), true, false, false)
        }

        @JvmStatic
        fun toShortTime(timeMs: Long): String {
            return toShortDate(timeMs, false, false, true)
        }

        @JvmStatic
        fun toShortDate(timeMs: Long, showDate: Boolean, showYear: Boolean, showHours: Boolean): String {
            return toShortDate(Date(timeMs), showDate, showYear, showHours)
        }

        /**
         * Input example: "2022-09-11T23:39:38+00:00"<br></br>
         * https://stackoverflow.com/questions/2597083/illegal-pattern-character-t-when-parsing-a-date-string-to-java-util-date<br></br>
         * https://stackoverflow.com/questions/7681782/simpledateformat-unparseable-date-exception
         */
        @JvmStatic
        fun toShortDate(timestamp: String?, showDate: Boolean, showYear: Boolean, showHours: Boolean): String {
            return toShortDate(toDate(timestamp), showDate, showYear, showHours)
        }

        @JvmStatic
        private fun toShortDate(date: Date?, showDate: Boolean, showYear: Boolean, showHours: Boolean): String {
            val locale = Locale.getDefault()
            val prefs = GlobalPreferences.sInstance
            val is24Hour = if (prefs != null) prefs.is24HourLocaleEnabled() else is24HourLocale(locale)
            var datePattern = if (is24Hour) "EEE d MMM" else "EEE MMM d"
            var yearPattern = "y"
            var hoursPattern = if (is24Hour) "H:mm" else "h:mm a"

            datePattern = if (showDate) datePattern else ""
            yearPattern = if (showYear) yearPattern else ""
            hoursPattern = if (showHours) hoursPattern else ""

            // details: https://docs.oracle.com/javase/7/docs/api/java/text/SimpleDateFormat.html
            val sdf = SimpleDateFormat(Helpers.combineItems(" ", datePattern, yearPattern, hoursPattern), locale)

            return sdf.format(date)
        }

        @JvmStatic
        fun is24HourLocale(): Boolean {
            return is24HourLocale(Locale.getDefault())
        }

        @JvmStatic
        private fun is24HourLocale(locale: Locale): Boolean {
            return !Helpers.equalsAny(locale.language, "en", "es", "pt", "fr", "hi", "tl", "ar", "sw", "bn", "ur")
        }

        /**
         * Example output: 20260428-015416
         */
        @JvmStatic
        fun createTimestamp(): String {
            return SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date())
        }
    }
}
