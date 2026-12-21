package com.campsite1191.cove.media.youtubeapi.formatbuilders.mpdbuilder

import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaFormat

interface MPDParser {
    fun parse(): List<MediaFormat>?
}
