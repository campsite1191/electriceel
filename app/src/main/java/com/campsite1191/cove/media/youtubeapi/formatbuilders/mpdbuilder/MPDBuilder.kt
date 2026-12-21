package com.campsite1191.cove.media.youtubeapi.formatbuilders.mpdbuilder

import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaFormat
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaSubtitle
import java.io.InputStream

interface MPDBuilder {
    companion object {
        const val VIDEO_MP4 = "video/mp4"
        const val AUDIO_MP4 = "audio/mp4"
    }

    fun build(): InputStream?
    fun isEmpty(): Boolean
    fun append(mediaItem: MediaFormat)
    fun append(subs: List<MediaSubtitle>)
    fun append(sub: MediaSubtitle)
    fun isDynamic(): Boolean
    fun limitVideoCodec(codec: String?)
    fun limitAudioCodec(codec: String?)
}
