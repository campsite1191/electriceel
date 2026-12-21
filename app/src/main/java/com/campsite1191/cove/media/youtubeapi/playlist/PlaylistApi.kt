package com.campsite1191.cove.media.youtubeapi.playlist

import com.campsite1191.cove.media.googlecommon.common.converters.jsonpath.WithJsonPath
import com.campsite1191.cove.media.youtubeapi.actions.models.ActionResult
import com.campsite1191.cove.media.youtubeapi.playlist.models.PlaylistsResult
import retrofit2.Call
import retrofit2.http.Body
import retrofit2.http.Headers
import retrofit2.http.POST

/**
 * For signed users!
 */
@WithJsonPath
interface PlaylistApi {
    @Headers("Content-Type: application/json")
    @POST("https://www.youtube.com/youtubei/v1/playlist/get_add_to_playlist")
    fun getPlaylistsInfo(@Body playlistsInfoQuery: String?): Call<PlaylistsResult>

    @Headers("Content-Type: application/json")
    @POST("https://www.youtube.com/youtubei/v1/browse/edit_playlist")
    fun editPlaylist(@Body editPlaylistQuery: String?): Call<ActionResult>

    /**
     * Works with foreign playlists
     */
    @Headers("Content-Type: application/json")
    @POST("https://www.youtube.com/youtubei/v1/like/like")
    fun saveForeignPlaylist(@Body saveRemoveForeignPlaylistQuery: String?): Call<ActionResult>

    /**
     * Works with foreign playlists
     */
    @Headers("Content-Type: application/json")
    @POST("https://www.youtube.com/youtubei/v1/like/removelike")
    fun removeForeignPlaylist(@Body saveRemoveForeignPlaylistQuery: String?): Call<ActionResult>

    @Headers("Content-Type: application/json")
    @POST("https://www.youtube.com/youtubei/v1/playlist/create")
    fun createPlaylist(@Body createPlaylistQuery: String?): Call<ActionResult>

    /**
     * Works with user playlists
     */
    @Headers("Content-Type: application/json")
    @POST("https://www.youtube.com/youtubei/v1/playlist/delete")
    fun removePlaylist(@Body removePlaylistQuery: String?): Call<ActionResult>
}
