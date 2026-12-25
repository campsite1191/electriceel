package com.campsite1191.cove.model.search

import com.campsite1191.cove.R
import com.campsite1191.cove.media.mediaserviceinterfaces.data.SearchOptions
import com.campsite1191.cove.util.helpers.Helpers

/**
 * The active search filter and sort choices as string resources, in the order of the filter dialog:
 * upload date, duration, type, features, then relevance or view count. Empty when no choice is active
 * (relevance alone is the default and isn't shown).
 */
internal object SearchFilterSummary {
    fun labels(options: Int): List<Int> {
        val labels = ArrayList<Int>()

        uploadDateLabel(options)?.let(labels::add)
        durationLabel(options)?.let(labels::add)
        typeLabel(options)?.let(labels::add)

        if (Helpers.check(options, SearchOptions.FEATURE_LIVE)) labels.add(R.string.video_feature_live)
        if (Helpers.check(options, SearchOptions.FEATURE_4K)) labels.add(R.string.video_feature_4k)
        if (Helpers.check(options, SearchOptions.FEATURE_HDR)) labels.add(R.string.video_feature_hdr)

        val sortByViews = Helpers.check(options, SearchOptions.SORT_BY_VIEW_COUNT)
        if (labels.isEmpty() && !sortByViews) {
            return emptyList()
        }

        labels.add(
            if (sortByViews) {
                R.string.sort_by_views
            } else {
                R.string.sort_by_relevance
            }
        )
        return labels
    }

    private fun uploadDateLabel(options: Int): Int? = when {
        Helpers.check(options, SearchOptions.UPLOAD_DATE_LAST_HOUR) -> R.string.upload_date_last_hour
        Helpers.check(options, SearchOptions.UPLOAD_DATE_TODAY) -> R.string.upload_date_today
        Helpers.check(options, SearchOptions.UPLOAD_DATE_THIS_WEEK) -> R.string.upload_date_this_week
        Helpers.check(options, SearchOptions.UPLOAD_DATE_THIS_MONTH) -> R.string.upload_date_this_month
        Helpers.check(options, SearchOptions.UPLOAD_DATE_THIS_YEAR) -> R.string.upload_date_this_year
        else -> null
    }

    private fun durationLabel(options: Int): Int? = when {
        Helpers.check(options, SearchOptions.DURATION_UNDER_4) -> R.string.video_duration_under_4
        Helpers.check(options, SearchOptions.DURATION_BETWEEN_4_20) -> R.string.video_duration_between_4_20
        Helpers.check(options, SearchOptions.DURATION_OVER_20) -> R.string.video_duration_over_20
        else -> null
    }

    private fun typeLabel(options: Int): Int? = when {
        Helpers.check(options, SearchOptions.TYPE_VIDEO) -> R.string.content_type_video
        Helpers.check(options, SearchOptions.TYPE_CHANNEL) -> R.string.content_type_channel
        Helpers.check(options, SearchOptions.TYPE_PLAYLIST) -> R.string.content_type_playlist
        Helpers.check(options, SearchOptions.TYPE_MOVIE) -> R.string.content_type_movie
        else -> null
    }
}
