package com.campsite1191.cove.media.youtubeapi.search

import android.util.Base64
import com.campsite1191.cove.media.mediaserviceinterfaces.data.SearchOptions
import com.campsite1191.cove.sharedutils.helpers.Helpers
import java.io.ByteArrayOutputStream

/**
 * The "params" of a search: the filters and the sort order as YouTube's search filter menu writes them, a protobuf
 * message in base64 (URL-escaped, as the menu sends it):<br/>
 * 1: sort (1 rating, 2 upload date, 3 view count; none is relevance)<br/>
 * 2: filters {1: upload date (1 last hour … 5 this year), 2: type (1 video, 2 channel, 3 playlist, 4 movie),
 * 3: duration (1 under 4 min, 2 over 20 min, 3 between 4 and 20 min), 8: live, 14: 4K, 25: HDR}<br/>
 * Built from the options, so any combination is sent (a fixed table of combinations sent none for the ones it missed).
 */
internal class SearchFilterHelper private constructor() {
    companion object {
        private const val FIELD_SORT = 1
        private const val FIELD_FILTERS = 2

        private const val FIELD_UPLOAD_DATE = 1
        private const val FIELD_TYPE = 2
        private const val FIELD_DURATION = 3
        private const val FIELD_LIVE = 8
        private const val FIELD_4K = 14
        private const val FIELD_HDR = 25

        private const val TYPE_VIDEO = 1

        private const val SORT_BY_RATING = 1
        private const val SORT_BY_UPLOAD_DATE = 2
        private const val SORT_BY_VIEW_COUNT = 3

        /**
         * @return null for no filters (-1 or 0)
         */
        @JvmStatic
        fun toParams(options: Int): String? {
            if (options == -1 || options == 0) {
                return null
            }

            val uploadDate = getUploadDate(options)
            val duration = getDuration(options)
            var type = getType(options)
            val sortBy = getSortBy(options)

            // As YouTube's own menu: these apply to videos, so it adds the type when none is picked
            if (type == 0 && (uploadDate != 0 || duration != 0 || sortBy == SORT_BY_VIEW_COUNT || sortBy == SORT_BY_RATING)) {
                type = TYPE_VIDEO
            }

            val filters = ByteArrayOutputStream()
            writeVarintField(filters, FIELD_UPLOAD_DATE, uploadDate)
            writeVarintField(filters, FIELD_TYPE, type)
            writeVarintField(filters, FIELD_DURATION, duration)
            writeVarintField(filters, FIELD_LIVE, if (Helpers.check(options, SearchOptions.FEATURE_LIVE)) 1 else 0)
            writeVarintField(filters, FIELD_4K, if (Helpers.check(options, SearchOptions.FEATURE_4K)) 1 else 0)
            writeVarintField(filters, FIELD_HDR, if (Helpers.check(options, SearchOptions.FEATURE_HDR)) 1 else 0)

            val params = ByteArrayOutputStream()
            writeVarintField(params, FIELD_SORT, sortBy)
            if (filters.size() > 0) {
                writeTag(params, FIELD_FILTERS, 2)
                writeVarint(params, filters.size())
                val bytes = filters.toByteArray()
                params.write(bytes, 0, bytes.size)
            }

            if (params.size() == 0) {
                return null
            }

            // Escaped the same way the menu sends it: the value is URL-decoded on YouTube's side ('+' would turn into a space)
            val base64 = Base64.encodeToString(params.toByteArray(), Base64.NO_WRAP)
            return base64.replace("+", "%2B").replace("/", "%2F").replace("=", "%3D")
        }

        private fun getUploadDate(options: Int): Int {
            return when {
                Helpers.check(options, SearchOptions.UPLOAD_DATE_LAST_HOUR) -> 1
                Helpers.check(options, SearchOptions.UPLOAD_DATE_TODAY) -> 2
                Helpers.check(options, SearchOptions.UPLOAD_DATE_THIS_WEEK) -> 3
                Helpers.check(options, SearchOptions.UPLOAD_DATE_THIS_MONTH) -> 4
                Helpers.check(options, SearchOptions.UPLOAD_DATE_THIS_YEAR) -> 5
                else -> 0
            }
        }

        private fun getDuration(options: Int): Int {
            return when {
                Helpers.check(options, SearchOptions.DURATION_UNDER_4) -> 1
                Helpers.check(options, SearchOptions.DURATION_OVER_20) -> 2
                Helpers.check(options, SearchOptions.DURATION_BETWEEN_4_20) -> 3
                else -> 0
            }
        }

        private fun getType(options: Int): Int {
            return when {
                Helpers.check(options, SearchOptions.TYPE_VIDEO) -> TYPE_VIDEO
                Helpers.check(options, SearchOptions.TYPE_CHANNEL) -> 2
                Helpers.check(options, SearchOptions.TYPE_PLAYLIST) -> 3
                Helpers.check(options, SearchOptions.TYPE_MOVIE) -> 4
                else -> 0
            }
        }

        private fun getSortBy(options: Int): Int {
            return when {
                Helpers.check(options, SearchOptions.SORT_BY_UPLOAD_DATE) -> SORT_BY_UPLOAD_DATE
                Helpers.check(options, SearchOptions.SORT_BY_VIEW_COUNT) -> SORT_BY_VIEW_COUNT
                Helpers.check(options, SearchOptions.SORT_BY_RATING) -> SORT_BY_RATING
                else -> 0
            }
        }

        /**
         * Nothing for 0: an unset field
         */
        private fun writeVarintField(out: ByteArrayOutputStream, field: Int, value: Int) {
            if (value == 0) {
                return
            }

            writeTag(out, field, 0)
            writeVarint(out, value)
        }

        private fun writeTag(out: ByteArrayOutputStream, field: Int, wireType: Int) {
            writeVarint(out, (field shl 3) or wireType)
        }

        private fun writeVarint(out: ByteArrayOutputStream, value: Int) {
            var remaining = value

            while ((remaining and 0x7F.inv()) != 0) {
                out.write((remaining and 0x7F) or 0x80)
                remaining = remaining ushr 7
            }
            out.write(remaining)
        }
    }
}
