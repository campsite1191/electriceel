package com.liskovsoft.mediaserviceinterfaces.data

/**
 * The channel that uploaded a video
 */
interface VideoChannel {
    val channelId: String

    /**
     * With the leading "@"
     */
    val handle: String?

    /**
     * The name of the channel, null when unknown
     */
    val title: String?
}
