package com.campsite1191.cove.model.search

import com.campsite1191.cove.R
import com.campsite1191.cove.media.mediaserviceinterfaces.data.SearchOptions
import org.junit.Assert.assertEquals
import org.junit.Test

class SearchFilterSummaryTest {
    @Test
    fun noOptionsShowsNoSummary() {
        assertEquals(emptyList<Int>(), SearchFilterSummary.labels(0))
        assertEquals(emptyList<Int>(), SearchFilterSummary.labels(SearchOptions.SORT_BY_RELEVANCE))
    }

    @Test
    fun filtersKeepDialogOrderAndAppendRelevance() {
        val options = SearchOptions.UPLOAD_DATE_THIS_WEEK or
            SearchOptions.DURATION_UNDER_4 or
            SearchOptions.TYPE_VIDEO or
            SearchOptions.FEATURE_4K

        assertEquals(
            listOf(
                R.string.upload_date_this_week,
                R.string.video_duration_under_4,
                R.string.content_type_video,
                R.string.video_feature_4k,
                R.string.sort_by_relevance
            ),
            SearchFilterSummary.labels(options)
        )
    }

    @Test
    fun viewCountSortIsShown() {
        val options = SearchOptions.UPLOAD_DATE_TODAY or SearchOptions.SORT_BY_VIEW_COUNT

        assertEquals(
            listOf(R.string.upload_date_today, R.string.sort_by_views),
            SearchFilterSummary.labels(options)
        )
    }

    @Test
    fun viewCountSortAloneIsShown() {
        assertEquals(
            listOf(R.string.sort_by_views),
            SearchFilterSummary.labels(SearchOptions.SORT_BY_VIEW_COUNT)
        )
    }

    @Test
    fun featuresAndOtherFiltersAreIncluded() {
        val options = SearchOptions.FEATURE_LIVE or
            SearchOptions.FEATURE_HDR or
            SearchOptions.TYPE_CHANNEL or
            SearchOptions.DURATION_OVER_20

        assertEquals(
            listOf(
                R.string.video_duration_over_20,
                R.string.content_type_channel,
                R.string.video_feature_live,
                R.string.video_feature_hdr,
                R.string.sort_by_relevance
            ),
            SearchFilterSummary.labels(options)
        )
    }
}
