package com.campsite1191.cove.media.youtubeapi.playlist

import com.campsite1191.cove.media.youtubeapi.common.helpers.InnertubeRequest

import com.campsite1191.cove.media.googlecommon.common.helpers.RetrofitHelper
import com.campsite1191.cove.media.mediaserviceinterfaces.data.PlaylistInfo
import com.campsite1191.cove.media.youtubeapi.actions.models.ActionResult
import com.campsite1191.cove.media.youtubeapi.playlist.impl.YouTubePlaylistInfo
import com.campsite1191.cove.media.youtubeapi.playlist.models.PlaylistsResult
import retrofit2.Call

open class PlaylistService {
    private val mPlaylistManager: PlaylistApi = RetrofitHelper.create(PlaylistApi::class.java)

    open fun getPlaylistsInfo(videoId: String?): List<PlaylistInfo>? {
        val wrapper: Call<PlaylistsResult> =
            mPlaylistManager.getPlaylistsInfo(PlaylistApiHelper.getPlaylistsInfoQuery(videoId))

        return YouTubePlaylistInfo.from(RetrofitHelper.get(wrapper))
    }

    open fun addToPlaylist(playlistId: String?, videoId: String?) {
        editPlaylist(PlaylistApiHelper.getAddToPlaylistQuery(playlistId, videoId))
    }

    open fun removeFromPlaylist(playlistId: String?, videoId: String?) {
        editPlaylist(PlaylistApiHelper.getRemoveFromPlaylistsQuery(playlistId, videoId))
    }

    open fun removeWatched(playlistId: String?) {
        editPlaylist(PlaylistApiHelper.getRemoveWatchedQuery(playlistId))
    }

    /**
     * Throws when YouTube refused the edit or never got it (e.g. the playlist is full, 5000 videos at most)
     */
    private fun editPlaylist(editPlaylistQuery: InnertubeRequest) {
        val wrapper: Call<ActionResult> = mPlaylistManager.editPlaylist(editPlaylistQuery)

        RetrofitHelper.getWithErrorsStrict(wrapper)
    }

    open fun renamePlaylist(playlistId: String?, newName: String?) {
        val wrapper: Call<ActionResult> =
            mPlaylistManager.editPlaylist(PlaylistApiHelper.getRenamePlaylistsQuery(playlistId, newName))

        RetrofitHelper.getWithErrors(wrapper)
    }

    open fun setPlaylistOrder(playlistId: String?, playlistOrder: Int) {
        val wrapper: Call<ActionResult> =
            mPlaylistManager.editPlaylist(PlaylistApiHelper.getPlaylistOrderQuery(playlistId, playlistOrder))

        RetrofitHelper.getWithErrors(wrapper)
    }

    open fun savePlaylist(playlistId: String?) {
        val wrapper: Call<ActionResult> =
            mPlaylistManager.saveForeignPlaylist(PlaylistApiHelper.getSaveRemoveForeignPlaylistQuery(playlistId))

        RetrofitHelper.getWithErrors(wrapper)
    }

    open fun removePlaylist(playlistId: String) {
        if (playlistId.length < 5) {
            throw IllegalStateException("Built-in playlists cannot be removed")
        }

        try {
            // Try to remove foreign playlist first
            removeForeignPlaylist(playlistId)
        } catch (e: IllegalStateException) {
            // Then, delete user playlist
            removeUserPlaylist(playlistId)
        }
    }

    private fun removeForeignPlaylist(playlistId: String?) {
        val removeWrapper: Call<ActionResult> =
            mPlaylistManager.removeForeignPlaylist(PlaylistApiHelper.getSaveRemoveForeignPlaylistQuery(playlistId))
        val result: ActionResult? = RetrofitHelper.getWithErrors(removeWrapper)

        // The user's own playlist answers 404, which getWithErrors doesn't throw on
        if (result == null) {
            throw IllegalStateException("Not a saved playlist: $playlistId")
        }
    }

    private fun removeUserPlaylist(playlistId: String?) {
        val deleteWrapper: Call<ActionResult> =
            mPlaylistManager.removePlaylist(PlaylistApiHelper.getRemovePlaylistQuery(playlistId))
        RetrofitHelper.getWithErrors(deleteWrapper)
    }

    /**
     * @return id of the new playlist
     */
    open fun createPlaylist(playlistName: String?, videoId: String?): String? {
        return getNewPlaylistId(mPlaylistManager.createPlaylist(PlaylistApiHelper.getCreatePlaylistQuery(playlistName, videoId)))
    }

    /**
     * @return id of the new playlist
     */
    open fun createPlaylist(playlistName: String?, videoIds: List<String>): String? {
        return getNewPlaylistId(mPlaylistManager.createPlaylist(PlaylistApiHelper.getCreatePlaylistQuery(playlistName, videoIds)))
    }

    companion object {
        private fun getNewPlaylistId(wrapper: Call<ActionResult>): String {
            val result: ActionResult? = RetrofitHelper.getWithErrors(wrapper)
            val playlistId = result?.getPlaylistId()

            if (playlistId == null) {
                throw IllegalStateException("Can't create the playlist. Unknown error.")
            }

            return playlistId
        }
    }
}
