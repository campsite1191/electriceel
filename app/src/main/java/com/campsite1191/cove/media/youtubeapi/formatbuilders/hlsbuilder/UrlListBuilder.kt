package com.campsite1191.cove.media.youtubeapi.formatbuilders.hlsbuilder

import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaFormat

interface UrlListBuilder {
    fun append(mediaItem: MediaFormat)
    fun isEmpty(): Boolean
    fun buildUriList(): List<String>?
}
