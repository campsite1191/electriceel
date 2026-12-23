package com.campsite1191.cove.media.youtubeapi.playlist

import com.campsite1191.cove.media.googlecommon.common.converters.json.WithJson
import com.campsite1191.cove.media.youtubeapi.common.helpers.InnertubeRequest

import com.campsite1191.cove.media.youtubeapi.actions.models.ActionResult
import com.campsite1191.cove.media.youtubeapi.playlist.models.PlaylistsResult
import retrofit2.Call
import retrofit2.http.Body
import retrofit2.http.Headers
import retrofit2.http.POST

/**
 * For signed users!
 */
@WithJson
interface PlaylistApi {
    @Headers("Content-Type: application/json")
    @POST("https://www.youtube.com/youtubei/v1/playlist/get_add_to_playlist")
    fun getPlaylistsInfo(@Body playlistsInfoQuery: InnertubeRequest): Call<PlaylistsResult>

    @Headers("Content-Type: application/json")
    @POST("https://www.youtube.com/youtubei/v1/browse/edit_playlist")
    fun editPlaylist(@Body editPlaylistQuery: InnertubeRequest): Call<ActionResult>

    /**
     * Works with foreign playlists
     */
    @Headers("Content-Type: application/json")
    @POST("https://www.youtube.com/youtubei/v1/like/like")
    fun saveForeignPlaylist(@Body saveRemoveForeignPlaylistQuery: InnertubeRequest): Call<ActionResult>

    /**
     * Works with foreign playlists
     */
    @Headers("Content-Type: application/json")
    @POST("https://www.youtube.com/youtubei/v1/like/removelike")
    fun removeForeignPlaylist(@Body saveRemoveForeignPlaylistQuery: InnertubeRequest): Call<ActionResult>

    @Headers("Content-Type: application/json")
    @POST("https://www.youtube.com/youtubei/v1/playlist/create")
    fun createPlaylist(@Body createPlaylistQuery: InnertubeRequest): Call<ActionResult>

    /**
     * Works with user playlists
     */
    @Headers("Content-Type: application/json")
    @POST("https://www.youtube.com/youtubei/v1/playlist/delete")
    fun removePlaylist(@Body removePlaylistQuery: InnertubeRequest): Call<ActionResult>
}
