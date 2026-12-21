package com.campsite1191.cove.media.youtubeapi.next.v1.result

import com.campsite1191.cove.media.googlecommon.common.converters.jsonpath.JsonPath
import com.campsite1191.cove.media.youtubeapi.common.models.items.ItemWrapper
import com.campsite1191.cove.media.youtubeapi.common.models.items.VideoItem
import com.campsite1191.cove.media.youtubeapi.next.v1.models.ButtonStates
import com.campsite1191.cove.media.youtubeapi.next.v1.models.NextVideo
import com.campsite1191.cove.media.youtubeapi.next.v1.models.Playlist
import com.campsite1191.cove.media.youtubeapi.next.v1.models.SuggestedSection
import com.campsite1191.cove.media.youtubeapi.next.v1.models.VideoMetadata
import com.campsite1191.cove.media.youtubeapi.next.v1.models.VideoOwner

class WatchNextResult {
    /**
     * Sections == Rows in web app version
     */
    @JsonPath(
        "$.contents.singleColumnWatchNextResults.pivot.pivot.contents[*].shelfRenderer",
        "$.contents.singleColumnWatchNextResults.pivot.sectionListRenderer.contents[*].shelfRenderer"
    )
    private var mSuggestedSections: List<SuggestedSection>? = null

    @JsonPath(
        "$.contents.singleColumnWatchNextResults.results.results.contents[0].itemSectionRenderer.contents[0].videoMetadataRenderer",
        "$.contents.singleColumnWatchNextResults.results.results.contents[0].itemSectionRenderer.contents[0].musicWatchMetadataRenderer"
    ) // youtube music format
    private var mVideoMetadata: VideoMetadata? = null

    @JsonPath("$.contents.singleColumnWatchNextResults.results.results.contents[0].itemSectionRenderer.contents[0].videoMetadataRenderer.owner.videoOwnerRenderer")
    private var mVideoOwner: VideoOwner? = null

    @JsonPath(
        "$.contents.singleColumnWatchNextResults.autoplay.autoplay.sets[0].nextVideoRenderer.maybeHistoryEndpointRenderer",
        "$.contents.singleColumnWatchNextResults.autoplay.autoplay.sets[0].nextVideoRenderer.autoplayEndpointRenderer"
    ) // present only on playlist
    private var mNextVideo: NextVideo? = null

    @JsonPath("$.contents.singleColumnWatchNextResults.autoplay.autoplay.sets.replayVideoRenderer.pivotVideoRenderer") // V2
    private var mVideoDetails: VideoItem? = null

    @JsonPath("$.contents.singleColumnWatchNextResults.playlist.playlist")
    private var mPlaylist: Playlist? = null

    @JsonPath("$.contents.singleColumnWatchNextResults.autoplay.autoplay.replayVideoRenderer")
    private var mReplayItem: ItemWrapper? = null

    @JsonPath("$.transportControls.transportControlsRenderer")
    private var mButtonStates: ButtonStates? = null

    fun getSuggestedSections(): List<SuggestedSection>? = mSuggestedSections

    fun getVideoMetadata(): VideoMetadata? = mVideoMetadata

    fun getVideoOwner(): VideoOwner? = mVideoOwner

    fun getNextVideo(): NextVideo? = mNextVideo

    fun getPlaylist(): Playlist? = mPlaylist

    /**
     * Contains same info as video item<br/>
     * Used as the mark that next data is correct (other items might be empty).
     */
    fun getReplayItem(): ItemWrapper? = mReplayItem

    fun getButtonStates(): ButtonStates? = mButtonStates

    fun getVideoDetails(): VideoItem? = mVideoDetails
}
