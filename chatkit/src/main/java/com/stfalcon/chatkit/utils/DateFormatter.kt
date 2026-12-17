/*******************************************************************************
 * Copyright 2016 stfalcon.com
 * <p>
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 * <p>
 * http://www.apache.org/licenses/LICENSE-2.0
 * <p>
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 *******************************************************************************/

package com.stfalcon.chatkit.utils

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

class DateFormatter private constructor() {
    init {
        throw AssertionError()
    }

    companion object {
        @JvmStatic
        fun format(date: Date?, template: Template): String =
            format(date, template.get())

        @JvmStatic
        fun format(date: Date?, format: String): String {
            if (date == null) return ""
            return SimpleDateFormat(format, Locale.getDefault())
                .format(date)
        }

        @JvmStatic
        fun isSameDay(date1: Date?, date2: Date?): Boolean {
            if (date1 == null || date2 == null) {
                throw IllegalArgumentException("Dates must not be null")
            }
            val cal1 = Calendar.getInstance()
            cal1.time = date1
            val cal2 = Calendar.getInstance()
            cal2.time = date2
            return isSameDay(cal1, cal2)
        }

        @JvmStatic
        fun isSameDay(cal1: Calendar?, cal2: Calendar?): Boolean {
            if (cal1 == null || cal2 == null) {
                throw IllegalArgumentException("Dates must not be null")
            }
            return cal1.get(Calendar.ERA) == cal2.get(Calendar.ERA) &&
                cal1.get(Calendar.YEAR) == cal2.get(Calendar.YEAR) &&
                cal1.get(Calendar.DAY_OF_YEAR) == cal2.get(Calendar.DAY_OF_YEAR)
        }

        @JvmStatic
        fun isSameYear(date1: Date?, date2: Date?): Boolean {
            if (date1 == null || date2 == null) {
                throw IllegalArgumentException("Dates must not be null")
            }
            val cal1 = Calendar.getInstance()
            cal1.time = date1
            val cal2 = Calendar.getInstance()
            cal2.time = date2
            return isSameYear(cal1, cal2)
        }

        @JvmStatic
        fun isSameYear(cal1: Calendar?, cal2: Calendar?): Boolean {
            if (cal1 == null || cal2 == null) {
                throw IllegalArgumentException("Dates must not be null")
            }
            return cal1.get(Calendar.ERA) == cal2.get(Calendar.ERA) &&
                cal1.get(Calendar.YEAR) == cal2.get(Calendar.YEAR)
        }

        @JvmStatic
        fun isToday(calendar: Calendar?): Boolean {
            return isSameDay(calendar, Calendar.getInstance())
        }

        @JvmStatic
        fun isToday(date: Date?): Boolean {
            return isSameDay(date, Calendar.getInstance().time)
        }

        @JvmStatic
        fun isYesterday(calendar: Calendar?): Boolean {
            val yesterday = Calendar.getInstance()
            yesterday.add(Calendar.DAY_OF_MONTH, -1)
            return isSameDay(calendar, yesterday)
        }

        @JvmStatic
        fun isYesterday(date: Date?): Boolean {
            val yesterday = Calendar.getInstance()
            yesterday.add(Calendar.DAY_OF_MONTH, -1)
            return isSameDay(date, yesterday.time)
        }

        @JvmStatic
        fun isCurrentYear(date: Date?): Boolean {
            return isSameYear(date, Calendar.getInstance().time)
        }

        @JvmStatic
        fun isCurrentYear(calendar: Calendar?): Boolean {
            return isSameYear(calendar, Calendar.getInstance())
        }
    }

    /**
     * Interface used to format dates before they were displayed (e.g. dialogs time, messages date headers etc.).
     */
    fun interface Formatter {
        /**
         * Formats an string representation of the date object.
         *
         * @param date The date that should be formatted.
         * @return Formatted text.
         */
        fun format(date: Date?): String?
    }

    enum class Template(private val template: String) {
        STRING_DAY_MONTH_YEAR("d MMMM yyyy"),
        STRING_DAY_MONTH("d MMMM"),
        TIME("HH:mm");

        fun get(): String {
            return template
        }
    }
}
