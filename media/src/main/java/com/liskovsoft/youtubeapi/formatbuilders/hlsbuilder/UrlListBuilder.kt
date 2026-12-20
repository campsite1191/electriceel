package com.liskovsoft.youtubeapi.formatbuilders.hlsbuilder

import com.liskovsoft.mediaserviceinterfaces.data.MediaFormat

interface UrlListBuilder {
    fun append(mediaItem: MediaFormat)
    fun isEmpty(): Boolean
    fun buildUriList(): List<String>?
}
