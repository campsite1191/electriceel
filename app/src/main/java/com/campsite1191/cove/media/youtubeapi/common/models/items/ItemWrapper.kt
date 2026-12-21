package com.campsite1191.cove.media.youtubeapi.common.models.items

import com.campsite1191.cove.media.googlecommon.common.converters.jsonpath.JsonPath
import com.campsite1191.cove.media.youtubeapi.common.models.V2.TileItem

class ItemWrapper {
    @JsonPath("$.tileRenderer")
    private var mTileItem: TileItem? = null

    @JsonPath(
        "$.gridVideoRenderer",
        "$.pivotVideoRenderer", // suggested item
        "$.compactVideoRenderer" // history/search result item
    )
    private var mVideoItem: VideoItem? = null

    @JsonPath("$.tvMusicVideoRenderer")
    private var mMusicItem: MusicItem? = null

    @JsonPath(
        "$.gridRadioRenderer",
        "$.pivotRadioRenderer",
        "$.compactRadioRenderer"
    )
    private var mRadioItem: RadioItem? = null

    @JsonPath(
        "$.gridChannelRenderer",
        "$.pivotChannelRenderer",
        "$.compactChannelRenderer"
    )
    private var mChannelItem: ChannelItem? = null

    @JsonPath(
        "$.gridPlaylistRenderer",
        "$.pivotPlaylistRenderer",
        "$.compactPlaylistRenderer"
    )
    private var mPlaylistItem: PlaylistItem? = null

    fun getVideoItem(): VideoItem? = mVideoItem

    fun getMusicItem(): MusicItem? = mMusicItem

    fun getRadioItem(): RadioItem? = mRadioItem

    fun getChannelItem(): ChannelItem? = mChannelItem

    fun getPlaylistItem(): PlaylistItem? = mPlaylistItem

    fun getTileItem(): TileItem? = mTileItem

    fun isLive(): Boolean = mVideoItem?.isLive() ?: mTileItem?.isLive() ?: false

    fun isUpcoming(): Boolean = mVideoItem?.isUpcoming() ?: mTileItem?.isUpcoming() ?: false

    fun isMovie(): Boolean = mVideoItem?.isMovie() ?: mTileItem?.isMovie() ?: false
}
