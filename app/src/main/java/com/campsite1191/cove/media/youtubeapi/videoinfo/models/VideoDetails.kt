package com.campsite1191.cove.media.youtubeapi.videoinfo.models

import com.campsite1191.cove.media.googlecommon.common.converters.jsonpath.JsonPath
import com.campsite1191.cove.media.googlecommon.common.models.items.Thumbnail

class VideoDetails {
    @JsonPath("$.lengthSeconds")
    private var mLengthSeconds: String? = null

    @JsonPath("$.title")
    private var mTitle: String? = null

    @JsonPath("$.channelId")
    private var mChannelId: String? = null

    @JsonPath("$.videoId")
    private var mVideoId: String? = null

    @JsonPath("$.shortDescription")
    private var mShortDescription: String? = null

    @JsonPath("$.viewCount")
    private var mViewCount: String? = null

    @JsonPath("$.author")
    private var mAuthor: String? = null

    @JsonPath("$.isLive")
    private var mIsLive = false

    @JsonPath("$.isLiveContent")
    private var mIsLiveContent = false

    @JsonPath("$.isOwnerViewing")
    private var mIsOwnerViewing = false

    @JsonPath("$.thumbnail.thumbnails[*]")
    private var mThumbnails: List<Thumbnail>? = null

    @JsonPath("$.isLowLatencyLiveStream")
    private var mIsLowLatencyLiveStream = false

    /**
     * Of a live stream. Null when the answer doesn't say (e.g. a video's).
     */
    @JsonPath("$.isLiveDvrEnabled")
    private var mIsLiveDvrEnabled: Boolean? = null

    fun getLengthSeconds(): String? {
        return mLengthSeconds
    }

    fun getTitle(): String? {
        return mTitle
    }

    fun getChannelId(): String? {
        return mChannelId
    }

    fun getVideoId(): String? {
        return mVideoId
    }

    fun getShortDescription(): String? {
        return mShortDescription
    }

    fun getViewCount(): String? {
        return mViewCount
    }

    fun getAuthor(): String? {
        return mAuthor
    }

    /**
     * Live content != live translation
     */
    fun isLiveContent(): Boolean {
        return mIsLiveContent
    }

    /**
     * Live translation
     */
    fun isLive(): Boolean {
        return mIsLive
    }

    /**
     * Personal videos
     */
    fun isOwnerViewing(): Boolean {
        return mIsOwnerViewing
    }

    fun getThumbnails(): List<Thumbnail>? {
        return mThumbnails
    }

    fun isLowLatencyLiveStream(): Boolean {
        return mIsLowLatencyLiveStream
    }

    /**
     * A live stream with its DVR turned off (YouTube's "Station" is one): YouTube plays it at one position only, behind its head, and
     * answers a request for any other time with that one, so it can't be rewound (see MediaItemFormatInfo#isLiveDvrDisabled). Only
     * when the answer says so: one that doesn't say is taken for a stream that can be.
     */
    fun isLiveDvrDisabled(): Boolean {
        return mIsLive && mIsLiveDvrEnabled == false
    }
}
