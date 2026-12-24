package com.campsite1191.cove.presenter

import android.app.Activity
import androidx.annotation.Nullable
import com.campsite1191.cove.R
import com.campsite1191.cove.coroutines.TestFlows
import com.campsite1191.cove.di.BrowseProcessorManagerEntryPoint
import com.campsite1191.cove.di.ChannelGroupFilterDataEntryPoint
import com.campsite1191.cove.di.CollaborationManagerEntryPoint
import com.campsite1191.cove.di.GlobalPreferencesEntryPoint
import com.campsite1191.cove.di.MediaServiceEntryPoint
import com.campsite1191.cove.di.MembersDataEntryPoint
import com.campsite1191.cove.di.PlaylistOrderKeeperEntryPoint
import com.campsite1191.cove.di.ShortsDateManagerEntryPoint
import com.campsite1191.cove.di.StreamedManagerEntryPoint
import com.campsite1191.cove.di.VideoActionEntryPoint
import com.campsite1191.cove.di.VideoMenuPresenterEntryPoint
import com.campsite1191.cove.manager.HiddenVideoResolver
import com.campsite1191.cove.manager.MembershipManager
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaGroup
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaItem
import com.campsite1191.cove.media.youtubeapi.service.data.YouTubeMediaGroup
import com.campsite1191.cove.model.SimpleMediaItem
import com.campsite1191.cove.model.Video
import com.campsite1191.cove.model.VideoGroup
import com.campsite1191.cove.util.Utils
import com.campsite1191.cove.util.coroutines.Coroutines
import com.campsite1191.cove.view.ChannelUploadsView
import javax.inject.Provider
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper
import org.robolectric.shadows.ShadowToast

/**
 * Search inside the playlist shown (#156): its results in place of its cards, Back brings them back. The playlist is read whole once.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31])
class ChannelUploadsPresenterSearchTest {
    private lateinit var mView: FakeView
    private lateinit var mPresenter: ChannelUploadsPresenter
    private val mReads = ArrayList<String>()
    private lateinit var mRead: Flow<MediaGroup>

    @Before
    fun setUp() {
        GlobalPreferencesEntryPoint.from(RuntimeEnvironment.getApplication())
        ShadowToast.reset()

        mView = Robolectric.buildActivity(FakeView::class.java).setup().get()
        mPresenter = ChannelUploadsPresenter(
            RuntimeEnvironment.getApplication(),
            VideoActionEntryPoint.from(RuntimeEnvironment.getApplication()),
            MediaServiceEntryPoint.from(RuntimeEnvironment.getApplication()),
            HiddenVideoResolver(
                RuntimeEnvironment.getApplication(),
                StreamedManagerEntryPoint.from(RuntimeEnvironment.getApplication()),
                ShortsDateManagerEntryPoint.from(RuntimeEnvironment.getApplication()),
                MembershipManager(
                    RuntimeEnvironment.getApplication(),
                    dagger.Lazy { MembersDataEntryPoint.from(RuntimeEnvironment.getApplication()) }
                ),
                CollaborationManagerEntryPoint.from(RuntimeEnvironment.getApplication()),
                dagger.Lazy { MembersDataEntryPoint.from(RuntimeEnvironment.getApplication()) },
                Provider { ChannelGroupFilterDataEntryPoint.from(RuntimeEnvironment.getApplication()) }
            ),
            PlaylistOrderKeeperEntryPoint.from(RuntimeEnvironment.getApplication()),
            VideoMenuPresenterEntryPoint.from(RuntimeEnvironment.getApplication()),
            BrowseProcessorManagerEntryPoint.from(RuntimeEnvironment.getApplication())
        )
        mPresenter.view = mView
        mRead = TestFlows.just(
            group(
                item("v1", "Minecraft survival", "Builder"),
                item("v2", "Cooking pasta", "Chef"),
                item("v3", "Minecraft cooking", "Chef")
            )
        )
        mPresenter.mPlaylistReader = ChannelUploadsPresenter.PlaylistReader { playlistId ->
            mReads.add(playlistId)
            mRead
        }
        // The lookups of the shared managers (see HiddenVideoResolver) are other tests' (see HiddenVideoResolverTest)
        mPresenter.mHiddenResolver = ChannelUploadsPresenter.HiddenResolver { _, found -> found }
    }

    @After
    fun tearDown() {
        Utils.mainHandler.removeCallbacksAndMessages(null)
    }

    @Test
    fun theMatchesTakeThePlaceOfThePlaylist() {
        open(PLAYLIST_ID)

        search("minecraft")

        val shown = mView.last()
        assertEquals(VideoGroup.ACTION_REPLACE, shown.action)
        assertEquals(listOf("v1", "v3"), ids(shown.videos))
        assertEquals("minecraft", mView.mQuery)
        assertEquals("minecraft", mPresenter.searchQuery)
        assertEquals(listOf(PLAYLIST_ID), mReads)
    }

    @Test
    fun backBringsThePlaylistBackOnTheCardSelectedBefore() {
        open(PLAYLIST_ID)
        mView.mPosition = 1

        search("minecraft")
        mView.mPosition = 0

        assertTrue(mPresenter.onBack())

        val shown = mView.last()
        assertEquals(VideoGroup.ACTION_REPLACE, shown.action)
        assertEquals(listOf("v1", "v2"), ids(shown.videos))
        assertEquals(1, mView.mPosition)
        assertNull(mView.mQuery)
        assertNull(mPresenter.searchQuery)
        // The screen closes then
        assertFalse(mPresenter.onBack())
    }

    /**
     * A search of the results shown changes them: Back still brings the playlist back on the card selected before the first one
     */
    @Test
    fun anotherSearchReadsThePlaylistNoMore() {
        open(PLAYLIST_ID)
        mView.mPosition = 1

        search("minecraft")
        search("chef")

        assertEquals(listOf("v2", "v3"), ids(mView.last().videos))
        assertEquals(listOf(PLAYLIST_ID), mReads)

        assertTrue(mPresenter.onBack())
        assertEquals(1, mView.mPosition)
    }

    /**
     * A result plays on with the next video of the playlist (see SuggestionsController.findNextSectionVideo), not with the next result
     */
    @Test
    fun aResultIsInTheWholePlaylist() {
        open(PLAYLIST_ID)

        search("minecraft")

        val first = mView.last().videos[0]
        assertEquals(listOf("v1", "v2", "v3"), ids(first.getGroup()!!.videos))
        assertSame(first.getGroup(), mView.last().videos[1].getGroup())
    }

    @Test
    fun nothingFoundKeepsThePlaylist() {
        open(PLAYLIST_ID)
        val updates = mView.mUpdates.size

        search("knitting")

        assertEquals(updates, mView.mUpdates.size)
        assertNull(mPresenter.searchQuery)
        assertEquals(RuntimeEnvironment.getApplication().getString(R.string.nothing_found), ShadowToast.getTextOfLatestToast())
        assertFalse(mPresenter.onBack())
    }

    /**
     * A read that failed says why, with the host (see ErrorMessages), and the next search reads the playlist again
     */
    @Test
    fun aFailedReadSaysWhyAndIsReadAgain() {
        open(PLAYLIST_ID)
        val read = mRead
        mRead = TestFlows.error(IllegalStateException(Coroutines.NULL_RESULT + ": HTTP 429 (www.youtube.com)"))

        search("minecraft")

        assertEquals("HTTP 429 (www.youtube.com)", ShadowToast.getTextOfLatestToast())
        assertNull(mPresenter.searchQuery)

        mRead = read
        search("minecraft")

        assertEquals(listOf(PLAYLIST_ID, PLAYLIST_ID), mReads)
        assertEquals(listOf("v1", "v3"), ids(mView.last().videos))
    }

    /**
     * A mix is endless: no search box, and nothing is read
     */
    @Test
    fun aMixIsntSearched() {
        open("RDMM")

        assertFalse(mView.mIsSearchEnabled)

        search("minecraft")

        assertEquals(emptyList<String>(), mReads)
        assertNull(mPresenter.searchQuery)
    }

    @Test
    fun aPlaylistHasTheSearchBox() {
        open(PLAYLIST_ID)

        assertTrue(mView.mIsSearchEnabled)
        assertTrue(mPresenter.canSearch())
    }

    /**
     * Another playlist opened reads its own videos
     */
    @Test
    fun anotherPlaylistIsReadForItsSearch() {
        open(PLAYLIST_ID)
        search("minecraft")

        mPresenter.clear()
        open("PLother")
        search("minecraft")

        assertEquals(listOf(PLAYLIST_ID, "PLother"), mReads)
    }

    /**
     * The playlist's first page, as the screen shows it when it's open
     */
    private fun open(playlistId: String) {
        val card = Video()
        card.channelId = "VL$playlistId"
        card.title = "Test playlist"
        mPresenter.setChannel(card)
        mPresenter.update(group(item("v1", "Minecraft survival", "Builder"), item("v2", "Cooking pasta", "Chef")))
        ShadowLooper.idleMainLooper()
    }

    private fun search(query: String) {
        mPresenter.onSearchSubmit(query)
        awaitSearch()
    }

    /**
     * The lookups of the results (see HiddenVideoResolver) may answer on other threads: the main thread runs until the search ends
     */
    private fun awaitSearch() {
        val deadlineMs = System.currentTimeMillis() + 10_000

        while (System.currentTimeMillis() < deadlineMs) {
            ShadowLooper.idleMainLooper()

            if (!Coroutines.isAnyActionRunning(getSearchAction())) {
                return
            }

            try {
                Thread.sleep(10)
            } catch (e: InterruptedException) {
                throw IllegalStateException(e)
            }
        }

        throw AssertionError("The search didn't end")
    }

    private fun getSearchAction(): Job? {
        try {
            val field = ChannelUploadsPresenter::class.java.getDeclaredField("mSearchAction")
            field.isAccessible = true
            return field.get(mPresenter) as Job?
        } catch (e: ReflectiveOperationException) {
            throw IllegalStateException(e)
        }
    }

    private fun group(vararg items: MediaItem): MediaGroup {
        val group = YouTubeMediaGroup(MediaGroup.TYPE_CHANNEL_UPLOADS)
        group.setMediaItems(items.toList())
        return group
    }

    private fun item(videoId: String, title: String, author: String): MediaItem {
        val video = Video()
        video.videoId = videoId
        video.playlistId = PLAYLIST_ID
        video.title = title
        video.author = author
        return SimpleMediaItem.from(video)
    }

    private fun ids(videos: List<Video>): List<String?> = videos.map { it.videoId }

    class FakeView :
        Activity(),
        ChannelUploadsView {
        val mUpdates = ArrayList<VideoGroup>()
        var mPosition = -1
        var mIsSearchEnabled = false
        var mQuery: String? = null

        fun last(): VideoGroup = mUpdates[mUpdates.size - 1]

        override fun update(videoGroup: VideoGroup) {
            // As it's shown: the group's action is set again after (see ChannelUploadsPresenter.closeSearch)
            val copy = VideoGroup.from(ArrayList(videoGroup.videos))
            copy.action = videoGroup.action
            mUpdates.add(copy)
        }

        override fun showProgressBar(show: Boolean) {
        }

        override fun clear() {
        }

        override val position: Int
            get() = mPosition

        override fun setPosition(index: Int) {
            mPosition = index
        }

        override fun setSearchEnabled(enabled: Boolean) {
            mIsSearchEnabled = enabled
        }

        override fun setSearchQuery(@Nullable query: String?) {
            mQuery = query
        }

        override fun setKind(hasToggle: Boolean, isShorts: Boolean) {
        }
    }

    companion object {
        private const val PLAYLIST_ID = "PLtest"
    }
}
