package com.campsite1191.cove.smartyoutubetv2.common.misc

import android.content.Context
import com.campsite1191.cove.mediaserviceinterfaces.data.MediaGroup
import com.campsite1191.cove.smartyoutubetv2.common.R
import com.campsite1191.cove.smartyoutubetv2.common.prefs.OldVideosData
import java.util.Locale
import java.util.regex.Pattern

/**
 * Hides videos older than the period of the Hide content setting (see OldVideosData).<br></br>
 * The age comes from the relative date on the card (e.g. "1.2M views • 3 years ago"). Only English dates are known:
 * a video without one (e.g. live, upcoming, another app language) is never hidden.
 */
class OldVideoFilter {
    companion object {
        // "3 years ago", "Streamed 2 months ago", "1 week ago". YouTube might put a no-break space between the words.
        private val RELATIVE_DATE = Pattern.compile(
            "(\\d{1,4})[\\s\\u00A0]+(second|minute|hour|day|week|month|year)s?[\\s\\u00A0]+ago",
            Pattern.CASE_INSENSITIVE
        )
        private const val DAYS_IN_WEEK = 7
        private const val DAYS_IN_MONTH = 30
        private const val DAYS_IN_YEAR = 365

        /**
         * @param sectionId the browse section the video is shown in (MediaGroup.TYPE_*)
         * @param info the second title of the card
         */
        @JvmStatic
        fun isHidden(context: Context, sectionId: Int, info: CharSequence?): Boolean {
            val data = OldVideosData.instance(context)

            return data.isHidingEnabled(sectionId) && isOlderThan(info, data.getPeriodMonths())
        }

        /**
         * The section can be picked in the settings. History is left alone, and the local lists (e.g. the playback queue, the Unhide
         * section) are never filtered.
         */
        @JvmStatic
        fun isSupportedSection(sectionId: Int): Boolean {
            return when (sectionId) {
                MediaGroup.TYPE_HISTORY,
                MediaGroup.TYPE_SETTINGS,
                MediaGroup.TYPE_PLAYBACK_QUEUE,
                MediaGroup.TYPE_BLOCKED_CHANNELS,
                MediaGroup.TYPE_BLOCKED_AI_CHANNELS,
                MediaGroup.TYPE_HIDDEN_VIDEOS -> false
                else -> true
            }
        }

        /**
         * @return e.g. "3 months" or "1 year"
         */
        @JvmStatic
        fun getPeriodTitle(context: Context, months: Int): String {
            if (months % 12 == 0) {
                return context.resources.getQuantityString(R.plurals.years, months / 12, (months / 12).toString())
            }

            return context.resources.getQuantityString(R.plurals.months, months, months.toString())
        }

        /**
         * YouTube rounds the age down (e.g. "1 year ago" lasts until the second year), so a video shown as the period old is hidden.
         * A month is 30 days: "4 weeks ago" stays with the 1 month period, "11 months ago" with the 1 year one.
         */
        @JvmStatic
        fun isOlderThan(info: CharSequence?, months: Int): Boolean {
            val ageDays = getAgeDays(info)

            return ageDays != -1 && ageDays >= months * DAYS_IN_MONTH
        }

        /**
         * @return the age in days or -1 when the text has no relative date
         */
        @JvmStatic
        fun getAgeDays(info: CharSequence?): Int {
            if (info == null) {
                return -1
            }

            val matcher = RELATIVE_DATE.matcher(info)

            if (!matcher.find()) {
                return -1
            }

            val count = Integer.parseInt(matcher.group(1))

            return when (matcher.group(2).lowercase(Locale.ROOT)) {
                "day" -> count
                "week" -> count * DAYS_IN_WEEK
                "month" -> count * DAYS_IN_MONTH
                "year" -> count * DAYS_IN_YEAR
                else -> 0 // seconds, minutes, hours
            }
        }
    }
}
