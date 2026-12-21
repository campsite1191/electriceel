package com.campsite1191.cove.youtubeapi.formatbuilders.mpdbuilder

import com.campsite1191.cove.mediaserviceinterfaces.data.MediaFormat

interface MPDParser {
    fun parse(): List<MediaFormat>?
}
