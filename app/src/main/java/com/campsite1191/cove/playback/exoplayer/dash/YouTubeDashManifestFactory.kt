package com.campsite1191.cove.playback.exoplayer.dash

import android.text.TextUtils
import android.util.Log
import androidx.media3.common.C
import androidx.media3.common.DrmInitData
import androidx.media3.common.DrmInitData.SchemeData
import androidx.media3.common.Format
import androidx.media3.common.Metadata
import androidx.media3.common.MimeTypes
import androidx.media3.exoplayer.dash.manifest.AdaptationSet
import androidx.media3.exoplayer.dash.manifest.BaseUrl
import androidx.media3.exoplayer.dash.manifest.DashManifest
import androidx.media3.exoplayer.dash.manifest.Period
import androidx.media3.exoplayer.dash.manifest.RangedUri
import androidx.media3.exoplayer.dash.manifest.Representation
import androidx.media3.exoplayer.dash.manifest.SegmentBase
import androidx.media3.exoplayer.dash.manifest.SegmentBase.SegmentList
import androidx.media3.exoplayer.dash.manifest.SegmentBase.SegmentTemplate
import androidx.media3.exoplayer.dash.manifest.SegmentBase.SegmentTimelineElement
import androidx.media3.exoplayer.dash.manifest.SegmentBase.SingleSegmentBase
import androidx.media3.exoplayer.dash.manifest.UrlTemplate
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaFormat
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaItemFormatInfo
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaSubtitle
import com.campsite1191.cove.media.sabr.manifest.VideoColorInfo
import com.campsite1191.cove.media.sabr.parser.models.SabrFormatMetadata
import com.campsite1191.cove.media.youtubeapi.formatbuilders.mpdbuilder.MediaFormatComparator
import com.campsite1191.cove.media.youtubeapi.formatbuilders.utils.ITagUtils
import com.campsite1191.cove.media.youtubeapi.formatbuilders.utils.MediaFormatUtils
import com.campsite1191.cove.util.helpers.Helpers
import java.util.TreeSet
import kotlin.math.ceil
import kotlin.properties.Delegates

/**
 * Builds the DASH manifest of a YouTube video from the formats the media service fetched: there is
 * no XML to parse (see [com.campsite1191.cove.playback.exoplayer.PlayerMediaSourceFactory]).
 */
open class YouTubeDashManifestFactory {
    private var nextId = 0
    private var formatInfo: MediaItemFormatInfo by Delegates.notNull()
    private var mp4Videos: MutableSet<MediaFormat> = TreeSet()
    private var webmVideos: MutableSet<MediaFormat> = TreeSet()
    private var mp4Audios: MutableMap<String, MutableSet<MediaFormat>> = HashMap()
    private var webmAudios: MutableMap<String, MutableSet<MediaFormat>> = HashMap()
    private var subtitles: MutableList<MediaSubtitle> = ArrayList()
    private var liveCaptions: MutableList<MediaFormat> = ArrayList()

    fun create(formatInfo: MediaItemFormatInfo): DashManifest {
        this.formatInfo = formatInfo
        val comparator = MediaFormatComparator()
        mp4Videos = TreeSet(comparator)
        webmVideos = TreeSet(comparator)
        mp4Audios = HashMap()
        webmAudios = HashMap()
        subtitles = ArrayList()
        liveCaptions = ArrayList()
        return buildManifest(formatInfo)
    }

    private fun buildManifest(formatInfo: MediaItemFormatInfo): DashManifest {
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
        periods.add(periodWithDurationMs.first)

        return DashManifest(
            availabilityStartTime,
            durationMs,
            minBufferTimeMs,
            dynamic,
            minUpdateTimeMs,
            timeShiftBufferDepthMs,
            suggestedPresentationDelayMs,
            publishTimeMs,
            null,
            null,
            null,
            null, // location: none (the visitor cookie is added by the data source factory)
            periods
        )
    }

    /**
     * The period ends at this duration and the chunk source drops every sample past it (see DefaultDashChunkSource.newMediaChunk).<br></br>
     * lengthSeconds is rounded to the second, so a video's is the end of its longest track (approxDurationMs is exact, see
     * MediaItemFormatInfo#getMediaDurationMs()). Rounded down, lengthSeconds cut the last second off (#43); rounded up, it's past
     * the media (9lKpEOEbr0U: 1972 of 1971.792 s), where a video stopped at its length never got ready, and the stall check
     * reloaded it from 0:00
     */
    private fun getDurationMs(formatInfo: MediaItemFormatInfo): Long {
        val lenSeconds = Helpers.parseLong(formatInfo.lengthSeconds)

        if (lenSeconds <= 0) {
            return C.TIME_UNSET
        }

        if (formatInfo.isLive) {
            return lenSeconds * 1_000
        }

        val durationMs = formatInfo.mediaDurationMs

        return if (durationMs > 0) durationMs else lenSeconds * 1_000
    }

    private fun parsePeriod(formatInfo: MediaItemFormatInfo): Pair<Period, Long> {
        val id = formatInfo.videoId
        val startMs = 0L // Should add real start time or make it unset?
        val durationMs = getDurationMs(formatInfo)
        val adaptationSets = ArrayList<AdaptationSet>()

        for (format in formatInfo.adaptiveFormats.orEmpty()) {
            append(format)
        }

        formatInfo.subtitles?.let { append(it) }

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

        for (subtitle in subtitles) {
            adaptationSets.add(parseAdaptationSet(listOf(subtitle)))
        }

        // A live stream has no subtitles of its own, only these. Both at once would list the same captions twice.
        if (subtitles.isEmpty()) {
            for (caption in liveCaptions) {
                adaptationSets.add(parseLiveCaptionAdaptationSet(caption))
            }
        }

        return Pair(Period(id, startMs, adaptationSets), durationMs)
    }

    private fun parseAdaptationSet(formats: Set<MediaFormat>): AdaptationSet {
        val id = nextId++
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

        return AdaptationSet(id.toLong(), contentType, representations, ArrayList(), ArrayList(), ArrayList())
    }

    private fun parseAdaptationSet(formats: List<MediaSubtitle>): AdaptationSet {
        val id = nextId++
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

        return AdaptationSet(id.toLong(), contentType, representations, ArrayList(), ArrayList(), ArrayList())
    }

    private fun parseLiveCaptionAdaptationSet(caption: MediaFormat): AdaptationSet {
        val id = nextId++
        val representationInfo = parseLiveCaptionRepresentation(caption)
        val representations = listOf(buildRepresentation(representationInfo, null, null, ArrayList()))

        return AdaptationSet(id.toLong(), C.TRACK_TYPE_TEXT, representations, ArrayList(), ArrayList(), ArrayList())
    }

    // Media3's package is @NonNullApi, but a live format without an init range has no initialization, and
    // SegmentBase.getInitialization handles that null, as the Java code relied on.
    @Suppress("TYPE_MISMATCH")
    private fun parseSegmentTemplate(format: MediaFormat): SegmentTemplate {
        val unitsPerSecond = 1_000_000

        // Present on live streams only.
        var segmentDurationUs = formatInfo.segmentDurationUs

        if (segmentDurationUs <= 0) {
            // Inaccurate. Present on past (!) live streams.
            segmentDurationUs = format.targetDurationSec * 1_000_000
        }

        var lengthSeconds = Integer.parseInt(requireNotNull(formatInfo.lengthSeconds))

        if (formatInfo.isLive || lengthSeconds <= 0) {
            // For premiere streams (length > 0) or regular streams (length == 0) set window that exceeds normal limits - 48hrs
            lengthSeconds = MAX_DURATION_SEC
        }

        // To make long streams (12hrs) seekable we should decrease size of the segment a bit
        val segmentDurationUnits = (segmentDurationUs.toLong() * unitsPerSecond / 1_000_000).toInt()
        // Increase count a bit to compensate previous tweak
        val segmentCount = ceil(lengthSeconds * unitsPerSecond.toDouble() / segmentDurationUnits).toInt()
        // The start segment's media time: the samples' times less it are the timeline's (see MediaItemFormatInfo#getStartSegmentTimeUs)
        val startSegmentTimeUs = formatInfo.startSegmentTimeUs
        // The units are microseconds (unitsPerSecond): not scaled, the product overflows on a long stream (20 million s)
        val offsetUnits =
            if (startSegmentTimeUs >= 0) startSegmentTimeUs else segmentDurationUnits.toLong() * formatInfo.startSegmentNum

        val timescale = unitsPerSecond.toLong()
        val presentationTimeOffset = offsetUnits
        val duration = segmentDurationUnits.toLong()
        val startNumber = formatInfo.startSegmentNum.toLong()
        val endNumber = C.INDEX_UNSET.toLong()
        val mediaTemplate = UrlTemplate.compile(format.url + "&sq=\$Number\$")
        val initializationTemplate: UrlTemplate? = null // ?

        val initialization = getLiveInitialization(format)

        val timeline = parseSegmentTimeline(offsetUnits, segmentDurationUnits.toLong(), segmentCount)

        return SegmentTemplate(
            castNullable(initialization),
            timescale,
            presentationTimeOffset,
            startNumber,
            endNumber,
            duration,
            timeline,
            /* availabilityTimeOffsetUs= */
            0,
            initializationTemplate,
            mediaTemplate,
            C.TIME_UNSET,
            C.TIME_UNSET
        )
    }

    /**
     * None without an init range: the format's URL alone is answered with the newest whole segment, a second segment loaded before the
     * first one played (3.2 MB, 1.7 s of a 4K start). Each segment starts with its init (ftyp, moov), so the first one played sets up
     * the extractor (see DefaultDashChunkSource#getNextChunk).
     */
    private fun getLiveInitialization(format: MediaFormat): RangedUri? {
        if (TextUtils.isEmpty(format.init) && format.sourceUrl == null) {
            return null
        }

        return parseRangedUrl(format.sourceUrl, format.init)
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
            initialization, timescale, presentationTimeOffset,
            startNumber, duration, timeline, 0, segments,
            C.TIME_UNSET, C.TIME_UNSET
        )
    }

    private fun parseRangedUrl(urlText: String?, rangeText: String?): RangedUri {
        var rangeStart = 0L
        var rangeLength = C.LENGTH_UNSET.toLong()
        if (rangeText != null) {
            val rangeTextArray = rangeText.split("-")
            rangeStart = rangeTextArray[0].toLong()
            if (rangeTextArray.size == 2) {
                rangeLength = rangeTextArray[1].toLong() - rangeStart + 1
            }
        }

        return RangedUri(urlText, rangeStart, rangeLength)
    }

    private fun parseSegmentTimeline(format: MediaFormat): List<SegmentTimelineElement> {
        val timeline = ArrayList<SegmentTimelineElement>()

        val globalSegmentList = format.globalSegmentList ?: return timeline

        // From writeGlobalSegmentList
        var elapsedTime = 0L

        // SegmentURL tag
        for (segment in globalSegmentList) {
            val duration = Helpers.parseLong(segment, C.TIME_UNSET)
            val count = 1
            for (i in 0 until count) {
                timeline.add(SegmentTimelineElement(elapsedTime, duration))
                elapsedTime += duration
            }
        }

        return timeline
    }

    private fun parseSegmentTimeline(elapsedTime: Long, duration: Long, segmentCount: Int): List<SegmentTimelineElement> {
        val timeline = ArrayList<SegmentTimelineElement>()

        // From writeLiveMediaSegmentList
        var time = elapsedTime
        val count = 1 + segmentCount
        for (i in 0 until count) {
            timeline.add(SegmentTimelineElement(time, duration))
            time += duration
        }

        return timeline
    }

    private fun parseSegmentUrl(format: MediaFormat): List<RangedUri> {
        val segments = ArrayList<RangedUri>()

        val segmentUrlList = format.segmentUrlList ?: return segments

        // SegmentURL tag
        for (url in segmentUrlList) {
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
            val indexRange = indexRangeText.split("-")
            indexStart = indexRange[0].toLong()
            indexLength = indexRange[1].toLong() - indexStart + 1
        }

        val initialization = parseRangedUrl(format.sourceUrl, format.init)

        return SingleSegmentBase(initialization, timescale, presentationTimeOffset, indexStart, indexLength)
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
        val baseUrl = mediaFormat.url
        val label = mediaFormat.qualityLabel
        val isDrc = mediaFormat.isDrc
        val isVb = mediaFormat.isVb
        val lastModified = Helpers.parseLong(mediaFormat.lmt)
        val drmSchemeType: String? = null
        val drmSchemeDatas = ArrayList<SchemeData>()

        val format = buildFormat(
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

        var segmentBase: SegmentBase? = null

        if (MediaFormatUtils.isLiveMedia(mediaFormat)) {
            segmentBase = parseSegmentTemplate(mediaFormat)
        } else if (mediaFormat.segmentUrlList != null) {
            segmentBase = parseSegmentList(mediaFormat)
        } else if (mediaFormat.index != null && mediaFormat.index != NULL_INDEX_RANGE) { // json mediaFormat fix: index is null
            segmentBase = parseSegmentBase(mediaFormat)
        }

        segmentBase = segmentBase ?: SingleSegmentBase()

        return RepresentationInfo(
            format,
            baseUrl,
            segmentBase,
            drmSchemeType,
            drmSchemeDatas,
            Representation.REVISION_ID_DEFAULT
        )
    }

    private fun parseRepresentation(sub: MediaSubtitle): RepresentationInfo {
        // In the language the video was made in: the main role, the alternate one for the auto-generated subtitles, as
        // SabrManifestBuilder's (see MediaSubtitle#isOriginal, MediaSubtitle#isOriginalAuto). Not a default selection: ExoPlayer would
        // show it by itself when the app selects none. An auto-dub's transcript: the dub role (see MediaSubtitle#isAutoDub).
        val roleFlags = C.ROLE_FLAG_SUBTITLE or (if (sub.isOriginal) C.ROLE_FLAG_MAIN else 0) or
            (if (sub.isOriginalAuto) C.ROLE_FLAG_ALTERNATE else 0) or
            (if (sub.isAutoDub) C.ROLE_FLAG_DUB else 0)
        val selectionFlags = 0
        nextId++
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

        val format = buildFormat(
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

        return RepresentationInfo(
            format,
            baseUrl,
            segmentBase,
            drmSchemeType,
            drmSchemeDatas,
            Representation.REVISION_ID_DEFAULT
        )
    }

    /**
     * Listed as a video's subtitles are (see parseRepresentation(MediaSubtitle)): the vssId for the id, the track's name for the
     * language. Its segments are fetched as the audio and video ones are.
     */
    private fun parseLiveCaptionRepresentation(caption: MediaFormat): RepresentationInfo {
        nextId++ // as the other representations do
        val vssId = caption.captionVssId
        val name = caption.captionName

        val format = Format.Builder()
            .setId(vssId ?: caption.iTag)
            // Its name as YouTube gives it, for the lists (see parseRepresentation(MediaSubtitle))
            .setLabel(name)
            .setContainerMimeType(MimeTypes.APPLICATION_MP4)
            // The mp4 says tx3g, but the sample is a WebVTT document (see ChunkExtractorWrapper.BindingTrackOutput#format)
            .setSampleMimeType(MimeTypes.TEXT_VTT)
            .setSelectionFlags(0)
            .setRoleFlags(C.ROLE_FLAG_SUBTITLE)
            .setLanguage(name ?: caption.language)
            .build()

        return RepresentationInfo(
            format,
            caption.url,
            parseSegmentTemplate(caption),
            null,
            ArrayList(),
            Representation.REVISION_ID_DEFAULT
        )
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
        val drmSchemeType = representationInfo.drmSchemeType ?: extraDrmSchemeType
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
            // A subtitle's base URL can be null, as the Java code passed it: Media3 keeps it as it is.
            listOf(BaseUrl(castNullable(representationInfo.baseUrl))),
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
        val builder = Format.Builder()
            .setId(id)
            .setLabel(label)
            .setContainerMimeType(containerMimeType)
            .setSampleMimeType(sampleMimeType)
            .setCodecs(codecs)
            .setAverageBitrate(bitrate)
            .setSelectionFlags(selectionFlags)
            .setRoleFlags(roleFlags)
            .setLanguage(language)

        if (sampleMimeType != null && MimeTypes.isVideo(sampleMimeType)) {
            return withSabrFlags(
                builder.setWidth(width).setHeight(height).setFrameRate(frameRate)
                    .setColorInfo(VideoColorInfo.of(id, codecs, sampleMimeType)).build(),
                isDrc,
                isVb,
                lastModified
            )
        } else if (sampleMimeType != null && MimeTypes.isAudio(sampleMimeType)) {
            return withSabrFlags(
                builder.setChannelCount(audioChannels).setSampleRate(audioSamplingRate).build(),
                isDrc,
                isVb,
                lastModified
            )
        }

        return builder.build()
    }

    protected open fun getContentType(format: Format): Int {
        val sampleMimeType = format.sampleMimeType
        if (TextUtils.isEmpty(sampleMimeType)) {
            return C.TRACK_TYPE_UNKNOWN
        } else if (MimeTypes.isVideo(sampleMimeType)) {
            return C.TRACK_TYPE_VIDEO
        } else if (MimeTypes.isAudio(sampleMimeType)) {
            return C.TRACK_TYPE_AUDIO
        } else if (mimeTypeIsRawText(sampleMimeType)) {
            return C.TRACK_TYPE_TEXT
        }
        return C.TRACK_TYPE_UNKNOWN
    }

    private fun append(subs: List<MediaSubtitle>) {
        subtitles.addAll(subs)
    }

    private fun append(sub: MediaSubtitle) {
        subtitles.add(sub)
    }

    private fun append(mediaItem: MediaFormat) {
        if (!MediaFormatUtils.checkMediaUrl(mediaItem)) {
            Log.e(TAG, "Media item doesn't contain required url field!")
            return
        }

        // NOTE: FORMAT_STREAM_TYPE_OTF not supported
        if (!MediaFormatUtils.isDash(mediaItem)) {
            return
        }

        if (isLiveCaption(mediaItem)) {
            liveCaptions.add(mediaItem)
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

        placeholder?.add(mediaItem) // NOTE: reverse order
    }

    private fun getMP4Audios(language: String?): MutableSet<MediaFormat> = getFormats(mp4Audios, language)

    private fun getWEBMAudios(language: String?): MutableSet<MediaFormat> = getFormats(webmAudios, language)

    protected open class RepresentationInfo(
        val format: Format,
        val baseUrl: String?,
        val segmentBase: SegmentBase,
        val drmSchemeType: String?,
        val drmSchemeDatas: ArrayList<SchemeData>,
        val revisionId: Long
    )

    private companion object {
        const val TAG = "YouTubeDashManifestFactory"
        const val NULL_INDEX_RANGE = "0-0"
        const val MAX_DURATION_SEC = 48 * 60 * 60

        /**
         * A live stream's captions come as text/mp4 formats segmented like its audio and video. 386 and 387 carry the same text, each
         * segment's one sample a srv3 document in 386 and a WebVTT one in 387; 406 came back empty (checked on news streams, 2026-11-06)
         */
        const val LIVE_CAPTION_VTT_ITAG = "387"

        /** The SABR-only flags ride on the format's metadata (see SabrFormatMetadata): Media3's Format has no fields for them. */
        fun withSabrFlags(format: Format, isDrc: Boolean, isVb: Boolean, lastModified: Long): Format {
            if (!isDrc && !isVb && lastModified <= 0) {
                return format
            }

            return format.buildUpon()
                .setMetadata(Metadata(SabrFormatMetadata(null, null, lastModified, isDrc, isVb)))
                .build()
        }

        /**
         * Derives a sample mimeType from a container mimeType and codecs attribute.
         *
         * @param containerMimeType The mimeType of the container.
         * @param codecs The codecs attribute.
         * @return The derived sample mimeType, or null if it could not be derived.
         */
        fun getSampleMimeType(containerMimeType: String?, codecs: String?): String? {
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
        fun mimeTypeIsRawText(mimeType: String?): Boolean = MimeTypes.isText(mimeType) ||
            MimeTypes.APPLICATION_TTML == mimeType ||
            MimeTypes.APPLICATION_MP4VTT == mimeType ||
            MimeTypes.APPLICATION_CEA708 == mimeType ||
            MimeTypes.APPLICATION_CEA608 == mimeType

        /**
         * Removes unnecessary [SchemeData]s with null [SchemeData.data].
         */
        fun filterRedundantIncompleteSchemeDatas(schemeDatas: ArrayList<SchemeData>) {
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

        fun isLiveCaption(mediaItem: MediaFormat): Boolean = LIVE_CAPTION_VTT_ITAG == mediaItem.iTag &&
            Helpers.startsWith(mediaItem.mimeType, "text/") &&
            MediaFormatUtils.isLiveMedia(mediaItem)

        /**
         * Media3's @NonNullApi marks a parameter non-null that its Java callers pass null to: a live format's initialization
         * (SegmentBase.getInitialization handles it) or a subtitle's base URL. Kotlin's type system has no other way to pass it.
         */
        @Suppress("UNCHECKED_CAST")
        fun <T> castNullable(value: Any?): T = value as T

        fun getFormats(formatMap: MutableMap<String, MutableSet<MediaFormat>>, language: String?): MutableSet<MediaFormat> {
            val key = language ?: "default"

            return formatMap.getOrPut(key) { TreeSet(MediaFormatComparator()) }
        }
    }
}
