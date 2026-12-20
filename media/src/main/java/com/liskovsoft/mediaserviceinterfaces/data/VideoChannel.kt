package com.liskovsoft.mediaserviceinterfaces.data

/**
 * The channel that uploaded a video
 */
interface VideoChannel {
    fun getChannelId(): String

    /**
     * With the leading "@"
     */
    fun getHandle(): String?

    /**
     * The name of the channel, null when unknown
     */
    fun getTitle(): String?
}
