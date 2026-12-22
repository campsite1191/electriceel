package com.campsite1191.cove.media.youtubeapi.actions

import com.campsite1191.cove.media.googlecommon.common.converters.json.APP_JSON

import com.campsite1191.cove.di.GlobalPreferencesEntryPoint

import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaItemMetadata
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaItemMetadata.Companion.LIKE_STATUS_DISLIKE
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaItemMetadata.Companion.LIKE_STATUS_INDIFFERENT
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaItemMetadata.Companion.LIKE_STATUS_LIKE
import com.campsite1191.cove.util.prefs.GlobalPreferences
import com.campsite1191.cove.media.youtubeapi.next.v2.gen.WatchNextResult
import com.campsite1191.cove.media.youtubeapi.next.v2.impl.MediaItemMetadataImpl
import com.campsite1191.cove.media.youtubeapi.service.internal.MediaServicePrefs
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

/**
 * The video's metadata shows the rating given in the app, which YouTube answers only a while after (see ActionsServiceWrapper)
 */
@RunWith(RobolectricTestRunner::class)
class RecentRatingsMetadataTest {
    private lateinit var ratings: RecentRatings

    @Before
    fun setUp() {
        GlobalPreferencesEntryPoint.from(RuntimeEnvironment.getApplication())
        ratings = ActionsServiceWrapper.instance().mRecentRatings
    }

    @After
    fun tearDown() {
        ratings.clear()
    }

    @Test
    fun ratingGivenInTheAppComesBeforeYouTubes() {
        val metadata = metadata("video1", "INDIFFERENT")
        assertEquals(LIKE_STATUS_INDIFFERENT, metadata.likeStatus)

        ratings.put("video1", LIKE_STATUS_LIKE)
        assertEquals(LIKE_STATUS_LIKE, metadata.likeStatus)

        ratings.put("video1", LIKE_STATUS_DISLIKE)
        assertEquals(LIKE_STATUS_DISLIKE, metadata.likeStatus)

        ratings.put("video1", LIKE_STATUS_INDIFFERENT)
        assertEquals(LIKE_STATUS_INDIFFERENT, metadata("video1", "LIKE").likeStatus)
    }

    @Test
    fun otherVideosKeepYouTubesRating() {
        ratings.put("video1", LIKE_STATUS_LIKE)

        assertEquals(LIKE_STATUS_DISLIKE, metadata("video2", "DISLIKE").likeStatus)
    }

    /**
     * Another account doesn't get the ratings given on this one
     */
    @Test
    fun ratingsAreForgotWhenTheAccountChanges() {
        ratings.put("video1", LIKE_STATUS_LIKE)

        MediaServicePrefs.onAccountChanged(null)

        assertEquals(LIKE_STATUS_INDIFFERENT, metadata("video1", "INDIFFERENT").likeStatus)
    }

    private fun metadata(videoId: String, likeStatus: String): MediaItemMetadata {
        val json = """
            {"contents": {"singleColumnWatchNextResults": {"results": {"results": {"contents": [
                {"itemSectionRenderer": {"contents": [{"videoMetadataRenderer": {"videoId": "$videoId", "likeStatus": "$likeStatus"}}]}}
            ]}}}}}
        """

        return MediaItemMetadataImpl(APP_JSON.decodeFromString<WatchNextResult>(json))
    }
}
