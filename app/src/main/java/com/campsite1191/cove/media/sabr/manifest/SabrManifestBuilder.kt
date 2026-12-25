package com.campsite1191.cove.media.sabr.manifest

import android.net.Uri
import android.text.TextUtils
import androidx.media3.common.C
import androidx.media3.common.DrmInitData
import androidx.media3.common.DrmInitData.SchemeData
import androidx.media3.common.Format
import androidx.media3.common.Metadata
import androidx.media3.common.MimeTypes
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaFormat
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaItemFormatInfo
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaSubtitle
import com.campsite1191.cove.media.sabr.manifest.SegmentBase.SegmentList
import com.campsite1191.cove.media.sabr.manifest.SegmentBase.SegmentTemplate
import com.campsite1191.cove.media.sabr.manifest.SegmentBase.SegmentTimelineElement
import com.campsite1191.cove.media.sabr.manifest.SegmentBase.SingleSegmentBase
import com.campsite1191.cove.media.sabr.parser.models.SabrFormatMetadata
import com.campsite1191.cove.media.sabr.protos.videostreaming.StreamerContext.ClientInfo
import com.campsite1191.cove.media.sabr.protos.videostreaming.StreamerContext.ClientName
import com.campsite1191.cove.media.youtubeapi.formatbuilders.mpdbuilder.MediaFormatComparator
import com.campsite1191.cove.media.youtubeapi.formatbuilders.utils.ITagUtils
import com.campsite1191.cove.media.youtubeapi.formatbuilders.utils.MediaFormatUtils
import com.campsite1191.cove.util.helpers.Helpers
import java.util.Locale
import java.util.TreeSet
import kotlin.properties.Delegates

/**
 * Builds a SABR manifest from the formats the media service fetched (see com.campsite1191.cove.media.sabr.SabrMediaSource).
 */
open class SabrManifestBuilder {
    private var idCounter = 0
    private var formatInfo: MediaItemFormatInfo by Delegates.notNull()
    private var mp4Videos: MutableSet<MediaFormat> by Delegates.notNull()
    private var webmVideos: MutableSet<MediaFormat> by Delegates.notNull()
    private var mp4Audios: MutableMap<String, MutableSet<MediaFormat>> by Delegates.notNull()
    private var webmAudios: MutableMap<String, MutableSet<MediaFormat>> by Delegates.notNull()
    private var subs: MutableList<MediaSubtitle> by Delegates.notNull()

    fun build(formatInfo: MediaItemFormatInfo): SabrManifest {
        this.formatInfo = formatInfo
        val comp = MediaFormatComparator()
        mp4Videos = TreeSet(comp)
        webmVideos = TreeSet(comp)
        mp4Audios = HashMap()
        webmAudios = HashMap()
        subs = ArrayList()
        return parseSabrManifest(formatInfo)
    }

    private fun parseSabrManifest(formatInfo: MediaItemFormatInfo): SabrManifest {
        val availabilityStartTime = C.TIME_UNSET
        val durationMs = getDurationMs(formatInfo)
        val minBufferTimeMs = 1500L // "PT1.500S"
        val timeShiftBufferDepthMs = C.TIME_UNSET
        val suggestedPresentationDelayMs = C.TIME_UNSET
        val publishTimeMs = C.TIME_UNSET
        val dynamic = false
        val minUpdateTimeMs = C.TIME_UNSET // 3155690800000L, "P100Y" no refresh (there is no dash url)

        val periods = ArrayList<Period>()

        val periodWithDurationMs = parsePeriod(formatInfo)
        if (periodWithDurationMs != null) {
            val period = periodWithDurationMs.first
            periods.add(period)
        }

        return SabrManifest(
            availabilityStartTime,
            durationMs,
            minBufferTimeMs,
            dynamic,
            minUpdateTimeMs,
            timeShiftBufferDepthMs,
            suggestedPresentationDelayMs,
            publishTimeMs,
            periods,
            requireNotNull(formatInfo.serverAbrStreamingUrl),
            formatInfo.videoPlaybackUstreamerConfig,
            formatInfo.poToken,
            requireNotNull(formatInfo.videoId),
            createClientInfo(formatInfo),
            formatInfo.visitorCookie,
            if (formatInfo.isLive) getLiveSegmentTargetDurationSec(formatInfo) else SabrManifest.NOT_LIVE,
            formatInfo.isLiveDvrDisabled
        )
    }

    /**
     * A live segment's length the server's media headers don't give (see SabrProcessor#processMediaHeader): the formats' target (1 s,
     * 2 s or 5 s by the stream's latency), else the average the dash info took from the head (see MediaItemFormatInfo#getSegmentDurationUs),
     * else a normal latency stream's
     */
    private fun getLiveSegmentTargetDurationSec(formatInfo: MediaItemFormatInfo): Int {
        if (formatInfo.adaptiveFormats != null) {
            for (format in requireNotNull(formatInfo.adaptiveFormats)) {
                if (format.targetDurationSec > 0) {
                    return format.targetDurationSec
                }
            }
        }

        val segmentDurationUs = formatInfo.segmentDurationUs

        return if (segmentDurationUs > 0) Math.max(1, Math.round(segmentDurationUs / 1_000_000f)) else DEFAULT_LIVE_SEGMENT_DURATION_SEC
    }

    /**
     * A video's: its media's, to the ms (see MediaItemFormatInfo#getMediaDurationMs()). Its whole seconds (lengthSeconds) are
     * rounded: past the end, or short of it. A live stream's: the 48 hours its timeline spans from the start segment, as the DASH
     * live manifest's segments do (see parseSegmentTemplate). Unset, the player had no duration: SABR representations have no index
     * to take it from (see PeriodSeekInfo), and the app's live position is the player's duration less a buffer.
     */
    private fun getDurationMs(formatInfo: MediaItemFormatInfo): Long {
        if (formatInfo.isLive) {
            return MAX_DURATION_SEC * 1_000L
        }

        val lenSeconds = Helpers.parseLong(formatInfo.lengthSeconds)

        if (lenSeconds <= 0) {
            return C.TIME_UNSET
        }

        val durationMs = formatInfo.mediaDurationMs

        return if (durationMs > 0) durationMs else lenSeconds * 1_000
    }

    private fun parsePeriod(formatInfo: MediaItemFormatInfo): Pair<Period, Long> {
        val id = formatInfo.videoId
        val startMs = 0L // Should add real start time or make it unset?
        val durationMs = getDurationMs(formatInfo)
        val adaptationSets = ArrayList<AdaptationSet>()

        for (format in requireNotNull(formatInfo.adaptiveFormats)) {
            append(format)
        }

        if (formatInfo.subtitles != null) {
            append(requireNotNull(formatInfo.subtitles))
        }

        // MXPlayer fix: write high quality formats first
        if (mp4Videos.isNotEmpty()) {
            adaptationSets.add(parseAdaptationSet(mp4Videos))
        }
        if (webmVideos.isNotEmpty()) {
            adaptationSets.add(parseAdaptationSet(webmVideos))
        }

        for (formats in mp4Audios.values) {
            adaptationSets.add(parseAdaptationSet(formats))
        }

        for (formats in webmAudios.values) {
            adaptationSets.add(parseAdaptationSet(formats))
        }

        for (subtitle in subs) {
            adaptationSets.add(parseAdaptationSet(listOf(subtitle)))
        }

        return Pair(Period(id, startMs, adaptationSets), durationMs)
    }

    private fun parseAdaptationSet(formats: Set<MediaFormat>): AdaptationSet {
        val id = idCounter++
        var contentType = C.TRACK_TYPE_UNKNOWN
        val label: String? = null
        val drmSchemeType: String? = null
        val drmSchemeDatas = ArrayList<SchemeData>()
        val representationInfos = ArrayList<RepresentationInfo>()

        for (format in formats) {
            val representationInfo = parseRepresentation(format)
            if (contentType == C.TRACK_TYPE_UNKNOWN) {
                contentType = getContentType(representationInfo.format)
            }
            representationInfos.add(representationInfo)
        }

        // Build the representations.
        val representations = ArrayList<Representation>(representationInfos.size)
        for (i in representationInfos.indices) {
            representations.add(
                buildRepresentation(
                    representationInfos[i],
                    label,
                    drmSchemeType,
                    drmSchemeDatas
                )
            )
        }

        return AdaptationSet(id, contentType, representations)
    }

    private fun parseAdaptationSet(formats: List<MediaSubtitle>): AdaptationSet {
        val id = idCounter++
        var contentType = C.TRACK_TYPE_UNKNOWN
        val label: String? = null
        val drmSchemeType: String? = null
        val drmSchemeDatas = ArrayList<SchemeData>()
        val representationInfos = ArrayList<RepresentationInfo>()

        for (format in formats) {
            val representationInfo = parseRepresentation(format)
            if (contentType == C.TRACK_TYPE_UNKNOWN) {
                contentType = getContentType(representationInfo.format)
            }
            representationInfos.add(representationInfo)
        }

        // Build the representations.
        val representations = ArrayList<Representation>(representationInfos.size)
        for (i in representationInfos.indices) {
            representations.add(
                buildRepresentation(
                    representationInfos[i],
                    label,
                    drmSchemeType,
                    drmSchemeDatas
                )
            )
        }

        return AdaptationSet(id, contentType, representations)
    }

    private fun parseSegmentTemplate(format: MediaFormat): SegmentTemplate {
        val unitsPerSecond = 1_000_000

        // Present on live streams only.
        var segmentDurationUs = formatInfo.segmentDurationUs

        if (segmentDurationUs <= 0) {
            // Inaccurate. Present on past (!) live streams.
            segmentDurationUs = format.targetDurationSec * 1_000_000
        }

        // Not a number (none given): as a live stream's 0, not a NumberFormatException that fails the open
        var lengthSeconds = Helpers.parseInt(formatInfo.lengthSeconds, 0)

        if (formatInfo.isLive || lengthSeconds <= 0) {
            // For premiere streams (length > 0) or regular streams (length == 0) set window that exceeds normal limits - 48hrs
            lengthSeconds = MAX_DURATION_SEC
        }

        // To make long streams (12hrs) seekable we should decrease size of the segment a bit
        val segmentDurationUnits = (segmentDurationUs * unitsPerSecond.toLong() / 1_000_000).toInt()
        val segmentCount = Math.ceil(lengthSeconds * unitsPerSecond.toDouble() / segmentDurationUnits).toInt()
        // The start segment's media time, as the DASH live manifest's (see YouTubeDashManifestFactory): the server's times (requests, media
        // headers, samples) less it are the timeline's, so a live stream plays at the same positions over SABR as over DASH. Not the
        // number × the average duration, which is seconds off on a stream with millions of segments (see
        // MediaItemFormatInfo#getStartSegmentTimeUs). The units are microseconds: not scaled, the product overflows on a long stream.
        val startSegmentTimeUs = formatInfo.startSegmentTimeUs
        val offsetUnits = if (startSegmentTimeUs >= 0) startSegmentTimeUs else segmentDurationUnits.toLong() * formatInfo.startSegmentNum

        val timescale = unitsPerSecond.toLong()
        val presentationTimeOffset = offsetUnits
        val duration = segmentDurationUnits.toLong()
        val startNumber = formatInfo.startSegmentNum.toLong()
        val endNumber = C.INDEX_UNSET.toLong()
        val url = formatInfo.serverAbrStreamingUrl
        val mediaTemplate = UrlTemplate.compile(url + "&sq=\$Number\$")
        val initializationTemplate: UrlTemplate? = null // ?

        val initialization = parseRangedUrl(format.sourceUrl, format.init)

        val timeline = parseSegmentTimeline(offsetUnits, segmentDurationUnits.toLong(), segmentCount)

        return SegmentTemplate(
            initialization,
            timescale,
            presentationTimeOffset,
            startNumber,
            endNumber,
            duration,
            timeline,
            initializationTemplate,
            mediaTemplate
        )
    }

    private fun parseSegmentList(format: MediaFormat): SegmentList {
        val timescale = 1L
        val presentationTimeOffset = 0L
        val duration = C.TIME_UNSET
        val startNumber = 1L

        val initialization = parseRangedUrl(format.sourceUrl, format.init)

        val timeline = parseSegmentTimeline(format)

        val segments = parseSegmentUrl(format)

        return SegmentList(
            initialization,
            timescale,
            presentationTimeOffset,
            startNumber,
            duration,
            timeline,
            segments
        )
    }

    private fun parseRangedUrl(urlText: String?, rangeText: String?): RangedUri {
        var rangeStart = 0L
        var rangeLength = C.LENGTH_UNSET.toLong()
        if (rangeText != null) {
            val rangeTextArray = rangeText.split("-".toRegex()).toTypedArray()
            rangeStart = rangeTextArray[0].toLong()
            if (rangeTextArray.size == 2) {
                rangeLength = rangeTextArray[1].toLong() - rangeStart + 1
            }
        }

        return RangedUri(urlText, rangeStart, rangeLength)
    }

    private fun parseSegmentTimeline(format: MediaFormat): MutableList<SegmentTimelineElement> {
        val timeline = ArrayList<SegmentTimelineElement>()

        if (format.globalSegmentList == null) {
            return timeline
        }

        // From writeGlobalSegmentList
        var elapsedTime = 0L

        // SegmentURL tag
        for (segment in requireNotNull(format.globalSegmentList)) {
            val duration = Helpers.parseLong(segment, C.TIME_UNSET)
            val count = 1
            for (i in 0 until count) {
                timeline.add(SegmentTimelineElement(elapsedTime, duration))
                elapsedTime += duration
            }
        }

        return timeline
    }

    /**
     * A live stream's segments of equal duration over its 48 h window, made when asked for: one built per segment was ~86k elements
     * per format at 2 s segments, built in the open stage on the main thread ("media source" 76-461 ms on live joins against a median
     * of 13 ms on VOD: 4A6ZHHRE iWrLeJy02tk, X1VT1GQG/MN33MSW2). The same elements, in the same order, as the list it replaces.
     */
    private fun parseSegmentTimeline(elapsedTime: Long, duration: Long, segmentCount: Int): List<SegmentTimelineElement> {
        // From writeLiveMediaSegmentList. Of an int segment count of Integer.MAX_VALUE (a zero duration), none, as the loop it replaces
        // made none.
        val count = Math.max(0, 1 + segmentCount)

        return LiveSegmentTimeline(elapsedTime, duration, count)
    }

    /**
     * Element i starts at the first one's start + i × the duration, as the elements added one after another did
     */
    private fun parseSegmentUrl(format: MediaFormat): MutableList<RangedUri> {
        val segments = ArrayList<RangedUri>()

        if (format.segmentUrlList == null) {
            return segments
        }

        // SegmentURL tag
        for (url in requireNotNull(format.segmentUrlList)) {
            segments.add(parseRangedUrl(url, null))
        }

        return segments
    }

    private fun parseSegmentBase(format: MediaFormat): SingleSegmentBase {
        val timescale = 1000L
        val presentationTimeOffset = 0L

        var indexStart = 0L
        var indexLength = 0L
        val indexRangeText = format.index
        if (indexRangeText != null) {
            val indexRange = indexRangeText.split("-".toRegex()).toTypedArray()
            indexStart = indexRange[0].toLong()
            indexLength = indexRange[1].toLong() - indexStart + 1
        }

        val initialization = parseRangedUrl(format.sourceUrl, format.init)

        return SingleSegmentBase(
            initialization,
            timescale,
            presentationTimeOffset,
            indexStart,
            indexLength
        )
    }

    private fun parseRepresentation(mediaFormat: MediaFormat): RepresentationInfo {
        val roleFlags = C.ROLE_FLAG_MAIN
        val selectionFlags = C.SELECTION_FLAG_DEFAULT
        val id = mediaFormat.iTag
        val bandwidth = Helpers.parseInt(mediaFormat.bitrate, Format.NO_VALUE)
        val mimeType = MediaFormatUtils.extractMimeType(mediaFormat)
        val codecs = MediaFormatUtils.extractCodecs(mediaFormat)
        val width = mediaFormat.width
        val height = mediaFormat.height
        val frameRate = Helpers.parseFloat(mediaFormat.fps, Format.NO_VALUE.toFloat())
        val audioChannels = Format.NO_VALUE
        val audioSamplingRate = Helpers.parseInt(ITagUtils.getAudioRateByTag(mediaFormat.iTag), Format.NO_VALUE)
        val language = mediaFormat.language
        val baseUrl = requireNotNull(formatInfo.serverAbrStreamingUrl)
        val label = mediaFormat.qualityLabel
        val isDrc = mediaFormat.isDrc
        val isVb = mediaFormat.isVb
        val lastModified = Helpers.parseLong(mediaFormat.lmt)
        val drmSchemeType: String? = null
        val drmSchemeDatas = ArrayList<SchemeData>()

        var format =
            buildFormat(
                id,
                label,
                mimeType,
                width,
                height,
                frameRate,
                audioChannels,
                audioSamplingRate,
                bandwidth,
                language,
                roleFlags,
                selectionFlags,
                codecs,
                isDrc,
                isVb,
                lastModified
            )

        if (!TextUtils.isEmpty(mediaFormat.xtags) ||
            !TextUtils.isEmpty(mediaFormat.audioTrackId)
        ) {
            val sabrMetadata = SabrFormatMetadata.from(format)

            format = format.buildUpon().setMetadata(
                Metadata(
                    SabrFormatMetadata(
                        mediaFormat.xtags,
                        mediaFormat.audioTrackId,
                        if (sabrMetadata != null) sabrMetadata.lastModified else Format.NO_VALUE.toLong(),
                        sabrMetadata != null && sabrMetadata.isDrc,
                        sabrMetadata != null && sabrMetadata.isVb,
                        isSuperResolution(mediaFormat.xtags)
                    )
                )
            ).build()
        }

        var segmentBase: SegmentBase? = null

        // Of the stream, not its URL: the SABR URL of a live stream doesn't say it (no live=1), and a finished one's may
        if (formatInfo.isLive) {
            segmentBase = parseSegmentTemplate(mediaFormat)
        } else if (mediaFormat.segmentUrlList != null) {
            segmentBase = parseSegmentList(mediaFormat)
        } else if (mediaFormat.index != null &&
            mediaFormat.index != NULL_INDEX_RANGE
        ) { // json mediaFormat fix: index is null
            segmentBase = parseSegmentBase(mediaFormat)
        }

        segmentBase = segmentBase ?: SingleSegmentBase()

        return RepresentationInfo(format, baseUrl, segmentBase, drmSchemeType, drmSchemeDatas, Representation.REVISION_ID_DEFAULT)
    }

    private fun parseRepresentation(sub: MediaSubtitle): RepresentationInfo {
        // In the language the video was made in: the main role, the alternate one for the auto-generated subtitles, as
        // YouTubeDashManifestFactory's (see MediaSubtitle#isOriginal, MediaSubtitle#isOriginalAuto). Not a default selection: ExoPlayer would
        // show it by itself when the app selects none. An auto-dub's transcript: the dub role (see MediaSubtitle#isAutoDub).
        val roleFlags = C.ROLE_FLAG_SUBTITLE or (if (sub.isOriginal) C.ROLE_FLAG_MAIN else 0) or (if (sub.isOriginalAuto) C.ROLE_FLAG_ALTERNATE else 0) or
            (if (sub.isAutoDub) C.ROLE_FLAG_DUB else 0)
        val selectionFlags = 0
        // The counter still increments, but the vssId is the id: unique and more meaningful
        idCounter++
        val bandwidth = 268
        val mimeType = sub.mimeType
        val codecs = sub.codecs
        val width = Format.NO_VALUE
        val height = Format.NO_VALUE
        val frameRate = Format.NO_VALUE.toFloat()
        val audioChannels = Format.NO_VALUE
        val audioSamplingRate = Format.NO_VALUE
        val language = if (sub.name == null) sub.languageCode else sub.name
        val baseUrl = sub.baseUrl
        // Its name as YouTube gives it, for the lists: the language is kept in lower case (see Util#normalizeLanguageCode)
        val label = sub.name
        val isDrc = false
        val isVb = false
        val lastModified = Format.NO_VALUE.toLong()
        val drmSchemeType: String? = null
        val drmSchemeDatas = ArrayList<SchemeData>()

        val format =
            buildFormat(
                // id,
                // use vssId as id to make it unique
                sub.vssId,
                label,
                mimeType,
                width,
                height,
                frameRate,
                audioChannels,
                audioSamplingRate,
                bandwidth,
                language,
                roleFlags,
                selectionFlags,
                codecs,
                isDrc,
                isVb,
                lastModified
            )

        val segmentBase: SegmentBase = SingleSegmentBase()

        return RepresentationInfo(format, requireNotNull(baseUrl), segmentBase, drmSchemeType, drmSchemeDatas, Representation.REVISION_ID_DEFAULT)
    }

    protected open fun buildRepresentation(
        representationInfo: RepresentationInfo,
        label: String?,
        extraDrmSchemeType: String?,
        extraDrmSchemeDatas: ArrayList<SchemeData>
    ): Representation {
        var format = representationInfo.format
        if (label != null) {
            format = format.buildUpon().setLabel(label).build()
        }
        val drmSchemeType = representationInfo.drmSchemeType
            ?: extraDrmSchemeType
        val drmSchemeDatas = representationInfo.drmSchemeDatas
        drmSchemeDatas.addAll(extraDrmSchemeDatas)
        if (drmSchemeDatas.isNotEmpty()) {
            filterRedundantIncompleteSchemeDatas(drmSchemeDatas)
            val drmInitData = DrmInitData(drmSchemeType, drmSchemeDatas)
            format = format.buildUpon().setDrmInitData(drmInitData).build()
        }
        return Representation.newInstance(
            representationInfo.revisionId,
            format,
            representationInfo.baseUrl,
            representationInfo.segmentBase
        )
    }

    protected open fun buildFormat(
        id: String?,
        label: String?,
        containerMimeType: String?,
        width: Int,
        height: Int,
        frameRate: Float,
        audioChannels: Int,
        audioSamplingRate: Int,
        bitrate: Int,
        language: String?,
        @C.RoleFlags roleFlags: Int,
        @C.SelectionFlags selectionFlags: Int,
        codecs: String?,
        isDrc: Boolean,
        isVb: Boolean,
        lastModified: Long
    ): Format {
        val sampleMimeType = getSampleMimeType(containerMimeType, codecs)
        if (sampleMimeType != null) {
            if (MimeTypes.isVideo(sampleMimeType)) {
                return withSabrFlags(
                    Format.Builder()
                        .setId(id)
                        .setLabel(label)
                        .setContainerMimeType(containerMimeType)
                        .setSampleMimeType(sampleMimeType)
                        .setCodecs(codecs)
                        .setAverageBitrate(bitrate)
                        .setWidth(width)
                        .setHeight(height)
                        .setFrameRate(frameRate)
                        .setColorInfo(VideoColorInfo.of(id, codecs, sampleMimeType))
                        .setSelectionFlags(selectionFlags)
                        .setRoleFlags(roleFlags)
                        .build(),
                    isDrc,
                    isVb,
                    lastModified
                )
            } else if (MimeTypes.isAudio(sampleMimeType)) {
                return withSabrFlags(
                    Format.Builder()
                        .setId(id)
                        .setLabel(label)
                        .setContainerMimeType(containerMimeType)
                        .setSampleMimeType(sampleMimeType)
                        .setCodecs(codecs)
                        .setAverageBitrate(bitrate)
                        .setChannelCount(audioChannels)
                        .setSampleRate(audioSamplingRate)
                        .setSelectionFlags(selectionFlags)
                        .setRoleFlags(roleFlags)
                        .setLanguage(language)
                        .build(),
                    isDrc,
                    isVb,
                    lastModified
                )
            } else if (mimeTypeIsRawText(sampleMimeType)) {
                return Format.Builder()
                    .setId(id)
                    .setLabel(label)
                    .setContainerMimeType(containerMimeType)
                    .setSampleMimeType(sampleMimeType)
                    .setCodecs(codecs)
                    .setAverageBitrate(bitrate)
                    .setSelectionFlags(selectionFlags)
                    .setRoleFlags(roleFlags)
                    .setLanguage(language)
                    .build()
            }
        }
        return Format.Builder()
            .setId(id)
            .setLabel(label)
            .setContainerMimeType(containerMimeType)
            .setSampleMimeType(sampleMimeType)
            .setCodecs(codecs)
            .setAverageBitrate(bitrate)
            .setSelectionFlags(selectionFlags)
            .setRoleFlags(roleFlags)
            .setLanguage(language)
            .build()
    }

    protected open fun getContentType(format: Format): Int {
        val sampleMimeType = format.sampleMimeType
        if (TextUtils.isEmpty(sampleMimeType)) {
            return C.TRACK_TYPE_UNKNOWN
        } else if (MimeTypes.isVideo(requireNotNull(sampleMimeType))) {
            return C.TRACK_TYPE_VIDEO
        } else if (MimeTypes.isAudio(sampleMimeType)) {
            return C.TRACK_TYPE_AUDIO
        } else if (mimeTypeIsRawText(sampleMimeType)) {
            return C.TRACK_TYPE_TEXT
        }
        return C.TRACK_TYPE_UNKNOWN
    }

    private fun append(subs: List<MediaSubtitle>) {
        this.subs.addAll(subs)
    }

    private fun append(sub: MediaSubtitle) {
        subs.add(sub)
    }

    private fun append(mediaItem: MediaFormat) {
        // NOTE: FORMAT_STREAM_TYPE_OTF not supported
        if (!MediaFormatUtils.isDash(mediaItem)) {
            return
        }

        var placeholder: MutableSet<MediaFormat>? = null
        val mimeType = MediaFormatUtils.extractMimeType(mediaItem)
        if (mimeType != null) {
            when (mimeType) {
                MediaFormatUtils.MIME_MP4_VIDEO -> placeholder = mp4Videos
                MediaFormatUtils.MIME_WEBM_VIDEO -> placeholder = webmVideos
                MediaFormatUtils.MIME_MP4_AUDIO -> placeholder = getMP4Audios(mediaItem.language)
                MediaFormatUtils.MIME_WEBM_AUDIO -> placeholder = getWEBMAudios(mediaItem.language)
            }
        }

        if (placeholder != null) {
            placeholder.add(mediaItem) // NOTE: reverse order
        }
    }

    private fun getMP4Audios(language: String?): MutableSet<MediaFormat> = getFormats(mp4Audios, language)

    private fun getWEBMAudios(language: String?): MutableSet<MediaFormat> = getFormats(webmAudios, language)

    protected class RepresentationInfo(
        val format: Format,
        val baseUrl: String,
        val segmentBase: SegmentBase,
        val drmSchemeType: String?,
        val drmSchemeDatas: ArrayList<SchemeData>,
        val revisionId: Long
    )

    companion object {
        private const val NULL_INDEX_RANGE = "0-0"
        private const val MAX_DURATION_SEC = 48 * 60 * 60
        private const val DEFAULT_LIVE_SEGMENT_DURATION_SEC = 5

        /**
         * The streams of the video the manifest plays, fetched again before they expire (see SabrManifest#refreshSession): put in use when
         * they're of the same client and have each of its formats as it was. Its tracks and what they buffered stay.
         *
         * @return whether they were put in use
         */
        fun refresh(manifest: SabrManifest, formatInfo: MediaItemFormatInfo): Boolean {
            val url = formatInfo.serverAbrStreamingUrl
            val config = formatInfo.videoPlaybackUstreamerConfig

            if (url == null || config == null || formatInfo.isLive || manifest.isLive() || formatInfo.clientInfo == null ||
                !Helpers.equals(manifest.videoId, formatInfo.videoId) ||
                createClientInfo(formatInfo) != manifest.clientInfo ||
                !hasFormats(manifest, formatInfo.adaptiveFormats)
            ) {
                return false
            }

            manifest.refreshSession(url, config, formatInfo.poToken)

            return true
        }

        /**
         * Each audio and video format of the manifest is one of them: the same itag, last modified time and tags. The requests name the
         * formats they're for by these.
         */
        private fun hasFormats(manifest: SabrManifest, formats: List<MediaFormat>?): Boolean {
            if (formats == null) {
                return false
            }

            val keys = HashSet<String>()

            for (format in formats) {
                keys.add(getFormatKey(format.iTag, Helpers.parseLong(format.lmt), format.xtags))
            }

            for (i in 0 until manifest.periodCount) {
                for (adaptationSet in manifest.getPeriod(i).adaptationSets) {
                    if (adaptationSet.type != C.TRACK_TYPE_AUDIO && adaptationSet.type != C.TRACK_TYPE_VIDEO) {
                        continue
                    }

                    for (representation in adaptationSet.representations) {
                        val format = representation.format

                        val sabrMetadata = SabrFormatMetadata.from(format)
                        val lastModified = if (sabrMetadata != null) sabrMetadata.lastModified else Format.NO_VALUE.toLong()

                        if (!keys.contains(getFormatKey(format.id, lastModified, getXtags(format)))) {
                            return false
                        }
                    }
                }
            }

            return true
        }

        private fun getFormatKey(itag: String?, lastModified: Long, xtags: String?): String = itag.toString() + "/" + lastModified + "/" + (xtags ?: "")

        /**
         * AI-upscaled video: YouTube marks the server's upscale of a lower resolution with an 'sr=1' token among the
         * semicolon-separated xTags (percent-encoded, e.g. "sr%3D1").
         */
        internal fun isSuperResolution(xTags: String?): Boolean {
            if (xTags == null) {
                return false
            }

            val decoded = Uri.decode(xTags)

            return decoded.split(';', '&').any { it.trim() == "sr=1" }
        }

        private fun getXtags(format: Format): String? {
            if (format.metadata == null) {
                return null
            }

            for (i in 0 until requireNotNull(format.metadata).length()) {
                if (requireNotNull(format.metadata).get(i) is SabrFormatMetadata) {
                    return (requireNotNull(format.metadata).get(i) as SabrFormatMetadata).xTags
                }
            }

            return null
        }

        /** The SABR-only flags ride on the format's metadata (see SabrFormatMetadata): Media3's Format has no fields for them. */
        private fun withSabrFlags(format: Format, isDrc: Boolean, isVb: Boolean, lastModified: Long): Format {
            if (!isDrc && !isVb && lastModified <= 0) {
                return format
            }

            return format.buildUpon().setMetadata(Metadata(SabrFormatMetadata(null, null, lastModified, isDrc, isVb))).build()
        }

        /**
         * Derives a sample mimeType from a container mimeType and codecs attribute.
         *
         * @param containerMimeType The mimeType of the container.
         * @param codecs The codecs attribute.
         * @return The derived sample mimeType, or null if it could not be derived.
         */
        private fun getSampleMimeType(containerMimeType: String?, codecs: String?): String? {
            if (MimeTypes.isAudio(containerMimeType)) {
                return MimeTypes.getAudioMediaMimeType(codecs)
            } else if (MimeTypes.isVideo(containerMimeType)) {
                return MimeTypes.getVideoMediaMimeType(codecs)
            } else if (mimeTypeIsRawText(containerMimeType)) {
                return containerMimeType
            } else if (MimeTypes.APPLICATION_MP4 == containerMimeType) {
                if (codecs != null) {
                    if (codecs.startsWith("stpp")) {
                        return MimeTypes.APPLICATION_TTML
                    } else if (codecs.startsWith("wvtt")) {
                        return MimeTypes.APPLICATION_MP4VTT
                    }
                }
            } else if (MimeTypes.APPLICATION_RAWCC == containerMimeType) {
                if (codecs != null) {
                    if (codecs.contains("cea708")) {
                        return MimeTypes.APPLICATION_CEA708
                    } else if (codecs.contains("eia608") || codecs.contains("cea608")) {
                        return MimeTypes.APPLICATION_CEA608
                    }
                }
                return null
            }
            return null
        }

        /**
         * Returns whether a mimeType is a text sample mimeType.
         *
         * @param mimeType The mimeType.
         * @return Whether the mimeType is a text sample mimeType.
         */
        private fun mimeTypeIsRawText(mimeType: String?): Boolean = MimeTypes.isText(mimeType) ||
            MimeTypes.APPLICATION_TTML == mimeType ||
            MimeTypes.APPLICATION_MP4VTT == mimeType ||
            MimeTypes.APPLICATION_CEA708 == mimeType ||
            MimeTypes.APPLICATION_CEA608 == mimeType

        /**
         * Removes unnecessary [SchemeData]s with null [SchemeData.data].
         */
        private fun filterRedundantIncompleteSchemeDatas(schemeDatas: ArrayList<SchemeData>) {
            for (i in schemeDatas.indices.reversed()) {
                val schemeData = schemeDatas[i]
                if (!schemeData.hasData()) {
                    for (j in schemeDatas.indices) {
                        if (schemeDatas[j].canReplace(schemeData)) {
                            // schemeData is incomplete, but there is another matching SchemeData which does contain
                            // data, so we remove the incomplete one.
                            schemeDatas.removeAt(i)
                            break
                        }
                    }
                }
            }
        }

        private fun getFormats(formatMap: MutableMap<String, MutableSet<MediaFormat>>, language: String?): MutableSet<MediaFormat> {
            val key = language ?: "default"

            var mediaFormats = formatMap[key]

            if (mediaFormats == null) {
                mediaFormats = TreeSet(MediaFormatComparator())
                formatMap[key] = mediaFormats
            }

            return mediaFormats
        }

        private fun createClientInfo(formatInfo: MediaItemFormatInfo): ClientInfo = createClientInfo(formatInfo.clientInfo)

        /**
         * Of the formats fetched again for a new session (see SabrManifest#requestSessionRefresh): null when they have no SABR stream
         */
        fun parseSession(formatInfo: MediaItemFormatInfo?): SabrSession? {
            if (formatInfo == null || formatInfo.serverAbrStreamingUrl == null || formatInfo.videoPlaybackUstreamerConfig == null ||
                formatInfo.clientInfo == null || formatInfo.adaptiveFormats == null
            ) {
                return null
            }

            val clientInfo: ClientInfo

            try {
                clientInfo = createClientInfo(formatInfo.clientInfo)
            } catch (e: RuntimeException) {
                return null // not a client the requests know (see ClientName)
            }

            val itags = HashSet<Int>()

            for (format in requireNotNull(formatInfo.adaptiveFormats)) {
                val itag = Helpers.parseInt(format.iTag)

                if (itag > 0) {
                    itags.add(itag)
                }
            }

            return SabrSession(
                requireNotNull(formatInfo.serverAbrStreamingUrl),
                requireNotNull(formatInfo.videoPlaybackUstreamerConfig),
                formatInfo.poToken,
                clientInfo,
                itags
            )
        }

        /**
         * Of the SABR requests (see StreamerContext)
         */
        fun createClientInfo(clientInfo: MediaItemFormatInfo.ClientInfo): ClientInfo = ClientInfo(
            client_name = ClientName.valueOf(clientInfo.clientName.uppercase(Locale.ROOT)),
            client_version = clientInfo.clientVersion,
            os_name = clientInfo.osName,
            os_version = clientInfo.osVersion
        )
    }
}
