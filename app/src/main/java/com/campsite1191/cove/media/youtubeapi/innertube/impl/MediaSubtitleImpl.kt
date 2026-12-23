package com.campsite1191.cove.media.youtubeapi.innertube.impl

import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaSubtitle
import com.campsite1191.cove.media.youtubeapi.common.helpers.AppClient
import com.campsite1191.cove.media.youtubeapi.innertube.models.CaptionTrack
import com.campsite1191.cove.media.youtubeapi.innertube.utils.getBaseUrl
import com.campsite1191.cove.media.youtubeapi.innertube.utils.getCodecs
import com.campsite1191.cove.media.youtubeapi.innertube.utils.getMimeType
import com.campsite1191.cove.media.youtubeapi.innertube.utils.getName

/**
 * @param original in the language the video was made in (see getOriginalCaptionTracks)
 * @param originalAuto in the language the video was made in, for the auto-generated subtitles (see getOriginalCaptionTracks)
 * @param autoDub the transcript of an auto-dubbed audio track (see getDubTranscripts)
 */
internal data class MediaSubtitleImpl(private val captionTrack: CaptionTrack, private val poToken: String?, private val client: AppClient,
                                      private val original: Boolean = false, private val originalAuto: Boolean = false,
                                      private val autoDub: Boolean = false) : MediaSubtitle {
    private val _baseUrl by lazy { captionTrack.getBaseUrl()?.let { if (poToken != null) "$it&pot=$poToken&c=${client.name}" else it } }
    private val _isTranslatable by lazy { captionTrack.isTranslatable ?: false }
    private val _languageCode by lazy { captionTrack.languageCode }
    private val _vssId by lazy { captionTrack.vssId }
    private val _name by lazy { captionTrack.getName() }
    private val _mimeType by lazy { captionTrack.getMimeType() }
    private val _codecs by lazy { captionTrack.getCodecs() }
    private val _type by lazy { captionTrack.kind }

    override val baseUrl: String? get() = _baseUrl

    override val isTranslatable: Boolean get() = _isTranslatable

    override val languageCode: String? get() = _languageCode

    override val vssId: String? get() = _vssId

    override val name: String? get() = _name

    override val mimeType: String get() = _mimeType

    override val codecs: String get() = _codecs

    override val type: String? get() = _type

    override val isOriginal get() = original

    override val isOriginalAuto get() = originalAuto

    override val isAutoDub get() = autoDub
}
