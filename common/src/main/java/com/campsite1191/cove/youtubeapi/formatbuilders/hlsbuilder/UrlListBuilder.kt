package com.campsite1191.cove.youtubeapi.formatbuilders.hlsbuilder

import com.campsite1191.cove.mediaserviceinterfaces.data.MediaFormat

interface UrlListBuilder {
    fun append(mediaItem: MediaFormat)
    fun isEmpty(): Boolean
    fun buildUriList(): List<String>?
}
