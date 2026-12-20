package com.liskovsoft.youtubeapi.formatbuilders.mpdbuilder

import com.liskovsoft.mediaserviceinterfaces.data.MediaFormat

interface MPDParser {
    fun parse(): List<MediaFormat>?
}
