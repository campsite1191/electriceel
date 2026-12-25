package com.campsite1191.cove.media.youtubeapi.playlist

import com.campsite1191.cove.media.googlecommon.common.helpers.RetrofitHelper
import com.campsite1191.cove.media.googlecommon.common.helpers.RetrofitOkHttpHelper
import com.campsite1191.cove.media.googlecommon.common.helpers.tests.TestHelpers
import com.campsite1191.cove.media.youtubeapi.actions.models.ActionResult
import com.campsite1191.cove.media.youtubeapi.playlist.models.PlaylistInfoItem
import com.campsite1191.cove.media.youtubeapi.playlist.models.PlaylistsResult
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.shadows.ShadowLog
import retrofit2.Call

@org.junit.experimental.categories.Category(com.campsite1191.cove.testing.LiveNetworkTest::class)
@RunWith(RobolectricTestRunner::class)
class PlaylistApiTest {
    private lateinit var mService: PlaylistApi

    @Before
    fun setUp() {
        // fix issue: No password supplied for PKCS#12 KeyStore
        // https://github.com/robolectric/robolectric/issues/5115
        System.setProperty("javax.net.ssl.trustStoreType", "JKS")

        ShadowLog.stream = System.out // catch Log class output

        mService = RetrofitHelper.create(PlaylistApi::class.java)

        RetrofitOkHttpHelper.authHeaders["Authorization"] = TestHelpers.authorizationValue
    }

    @Test
    fun testThatPlaylistResultNotEmpty() {
        val playlistsInfo = getPlaylistsInfo(TestHelpers.VIDEO_ID_AGE_RESTRICTED)

        assertTrue("Playlist info not empty", playlistsInfo != null && playlistsInfo.playlistsProp != null)

        testFields(playlistsInfo!!.playlistsProp!![0])
    }

    @Test
    fun testAddToPlaylist() {
        val playlistsInfo = getPlaylistsInfo(TestHelpers.VIDEO_ID_AGE_RESTRICTED)
        val firstPlaylistItem = playlistsInfo!!.playlistsProp!![0]

        val wrapper: Call<ActionResult> = mService.editPlaylist(
            PlaylistApiHelper.getAddToPlaylistQuery(
                firstPlaylistItem.playlistIdProp,
                TestHelpers.VIDEO_ID_AGE_RESTRICTED
            )
        )

        val actionResult = RetrofitHelper.get(wrapper)

        assertNotNull("Action result success", actionResult)

        assertTrue("Action successful", waitForSelected(firstPlaylistItem.playlistIdProp, true))
    }

    @Test
    fun testRemoveFromPlaylist() {
        val playlistsInfo = getPlaylistsInfo(TestHelpers.VIDEO_ID_AGE_RESTRICTED)
        val firstPlaylistItem = playlistsInfo!!.playlistsProp!![0]

        val wrapper: Call<ActionResult> = mService.editPlaylist(
            PlaylistApiHelper.getRemoveFromPlaylistsQuery(
                firstPlaylistItem.playlistIdProp,
                TestHelpers.VIDEO_ID_AGE_RESTRICTED
            )
        )

        val actionResult = RetrofitHelper.get(wrapper)

        assertNotNull("Action result success", actionResult)

        assertFalse("Action successful", waitForSelected(firstPlaylistItem.playlistIdProp, false))
    }

    /**
     * YouTube shows an edit some seconds later, and may list the playlists in another order then: the same playlist, read till it
     * shows the edit or time is up
     * @return whether the video is in the playlist, as last read
     */
    private fun waitForSelected(playlistId: String?, expected: Boolean): Boolean {
        var isSelected = !expected

        var waitedMs = 0L
        while (waitedMs <= EDIT_SHOWN_MS && isSelected != expected) {
            Thread.sleep(EDIT_POLL_MS)
            val playlistsInfo = getPlaylistsInfo(TestHelpers.VIDEO_ID_AGE_RESTRICTED)

            for (playlist in playlistsInfo!!.playlistsProp!!) {
                if (playlistId == playlist.playlistIdProp) {
                    isSelected = playlist.isSelected()
                }
            }

            waitedMs += EDIT_POLL_MS
        }

        return isSelected
    }

    private fun getPlaylistsInfo(videoId: String?): PlaylistsResult? {
        val wrapper: Call<PlaylistsResult> = mService.getPlaylistsInfo(PlaylistApiHelper.getPlaylistsInfoQuery(videoId))

        return RetrofitHelper.get(wrapper)
    }

    private fun testFields(playlist: PlaylistInfoItem) {
        assertNotNull("Playlist contains title", playlist.titleProp)
        assertNotNull("Playlist contains id", playlist.playlistIdProp)
        assertNotNull("Playlist contains other data", playlist.containsSelected)
    }

    private companion object {
        const val EDIT_SHOWN_MS = 30_000L
        const val EDIT_POLL_MS = 2_000L
    }
}
