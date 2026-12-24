package com.campsite1191.cove.util

import android.content.Context
import com.campsite1191.cove.config.prefs.MainUIData
import com.campsite1191.cove.di.GlobalPreferencesEntryPoint
import com.campsite1191.cove.di.MainUIDataEntryPoint
import com.campsite1191.cove.media.mediaserviceinterfaces.data.PlaylistInfo
import com.campsite1191.cove.model.Video
import com.campsite1191.cove.playback.models.ui.OptionItem
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

private const val SEPARATOR = ""

/**
 * The playlists of Add/Remove from playlist in the order picked in Sort options
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31])
class PlaylistOptionsTest {
    // As YouTube gives them: Watch later, then the latest edited first
    private val playlists = listOf(
        playlist("WL", "Watch later"),
        playlist("PLmusic", "Music"),
        playlist("PLzoo", "zoo"),
        playlist("PLarc", "Arc")
    )

    @Before
    fun setUp() {
        GlobalPreferencesEntryPoint.from(context())
        // Not from the defaults: another test may have picked another (see MainUIDataTest for them)
        data().setAddToPlaylistSorting(MainUIData.ADD_TO_PLAYLIST_SORTING_NAME)
    }

    @After
    fun tearDown() {
        data().setAddToPlaylistSorting(MainUIData.ADD_TO_PLAYLIST_SORTING_NAME)
        Utils.mainHandler.removeCallbacksAndMessages(null)
    }

    @Test
    fun byTitle() {
        assertEquals(listOf("Watch later", SEPARATOR, "Arc", "Music", "zoo"), titles(createOptions()))
    }

    @Test
    fun lastEditedKeepsYouTubesOrder() {
        data().setAddToPlaylistSorting(MainUIData.ADD_TO_PLAYLIST_SORTING_LAST_EDITED)

        assertEquals(listOf("Watch later", SEPARATOR, "Music", "zoo", "Arc"), titles(createOptions()))
    }

    /**
     * The player keeps the list for the next time: sorted by title, it's still in YouTube's order
     */
    @Test
    fun byTitleLeavesTheListGivenAsItIs() {
        val given = ArrayList(playlists)

        AppDialogUtil.createPlaylistOptions(context(), video(), null, given)

        assertEquals(playlists, given)
    }

    /**
     * The player's Add to playlist button is on as the dialog shows the video's playlists checked: the one it's played from too,
     * which YouTube doesn't mark as selected
     */
    @Test
    fun inThePlaylistItsPlayedFrom() {
        val video = video()
        video.playlistId = "PLzoo"

        assertTrue(AppDialogUtil.isInAnyPlaylist(context(), video, playlists))
        assertTrue(isChecked(AppDialogUtil.createPlaylistOptions(context(), video, null, playlists), "zoo"))
    }

    @Test
    fun inAPlaylistYouTubeMarks() {
        val marked = listOf(playlist("WL", "Watch later"), playlist("PLmusic", "Music", true))

        assertTrue(AppDialogUtil.isInAnyPlaylist(context(), video(), marked))
    }

    @Test
    fun inNoPlaylist() {
        assertFalse(AppDialogUtil.isInAnyPlaylist(context(), video(), playlists))
        assertFalse(AppDialogUtil.isInAnyPlaylist(context(), video(), null))
    }

    private fun createOptions(): List<OptionItem> = AppDialogUtil.createPlaylistOptions(context(), video(), null, playlists)

    private fun isChecked(options: List<OptionItem>, title: String): Boolean {
        for (option in options) {
            if (title == option.getTitle()?.toString()) {
                return option.isSelected()
            }
        }

        return false
    }

    private fun titles(options: List<OptionItem>): List<String?> = options.map { it.getTitle()?.toString() }

    private fun video(): Video = Video().apply { videoId = "video1" }

    private fun playlist(id: String, name: String, selected: Boolean = false): PlaylistInfo = object : PlaylistInfo {
        override val title: String = name
        override val playlistId: String = id
        override val isSelected: Boolean = selected
        override val size: Int = 0
        override val currentIndex: Int = -1

        override fun toString(): String = name
    }

    private fun data(): MainUIData = MainUIDataEntryPoint.from(context())

    private fun context(): Context = RuntimeEnvironment.getApplication()
}
