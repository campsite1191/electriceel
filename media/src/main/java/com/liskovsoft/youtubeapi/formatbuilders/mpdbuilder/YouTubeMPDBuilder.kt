package com.liskovsoft.youtubeapi.formatbuilders.mpdbuilder

import android.util.Log
import android.util.Xml
import com.liskovsoft.mediaserviceinterfaces.data.MediaFormat
import com.liskovsoft.mediaserviceinterfaces.data.MediaItemFormatInfo
import com.liskovsoft.mediaserviceinterfaces.data.MediaSubtitle
import com.liskovsoft.sharedutils.helpers.FileHelpers
import com.liskovsoft.youtubeapi.formatbuilders.mpdbuilder.YouTubeOtfSegmentParser.OtfSegment
import com.liskovsoft.youtubeapi.formatbuilders.utils.ITagUtils
import com.liskovsoft.youtubeapi.formatbuilders.utils.MediaFormatUtils
import org.xmlpull.v1.XmlSerializer
import java.io.IOException
import java.io.InputStream
import java.io.StringWriter
import java.util.Locale
import java.util.TreeSet

/**
 * Demos: https://github.com/Dash-Industry-Forum/dash-live-source-simulator/wiki/Test-URLs
 */
class YouTubeMPDBuilder private constructor(info: MediaItemFormatInfo) : MPDBuilder {
    companion object {
        private const val NULL_INDEX_RANGE = "0-0"
        private const val NULL_CONTENT_LENGTH = "0"
        private val TAG = YouTubeMPDBuilder::class.java.simpleName
        private const val MAX_DURATION_SEC = 48 * 60 * 60

        @JvmStatic
        fun from(formatInfo: MediaItemFormatInfo): MPDBuilder {
            val builder: MPDBuilder = YouTubeMPDBuilder(formatInfo)

            if (formatInfo.containsDashFormats()) {
                for (format in formatInfo.getAdaptiveFormats()!!) {
                    builder.append(format)
                }

                val subtitles = formatInfo.getSubtitles()

                if (subtitles != null) {
                    builder.append(subtitles)
                }
            }

            return builder
        }
    }

    private val mInfo: MediaItemFormatInfo = info
    private lateinit var mXmlSerializer: XmlSerializer
    private lateinit var mWriter: StringWriter
    private var mId: Int = 0
    private val mMP4Videos: MutableSet<MediaFormat>
    private val mWEBMVideos: MutableSet<MediaFormat>
    private val mMP4Audios: MutableMap<String, MutableSet<MediaFormat>>
    private val mWEBMAudios: MutableMap<String, MutableSet<MediaFormat>>
    private val mSubs: MutableList<MediaSubtitle>
    private val mSegmentParser: YouTubeOtfSegmentParser
    private var mLimitVideoCodec: String? = null
    private var mLimitAudioCodec: String? = null

    init {
        val comp = MediaFormatComparator()
        mMP4Videos = TreeSet(comp)
        mWEBMVideos = TreeSet(comp)
        mMP4Audios = HashMap()
        mWEBMAudios = HashMap()
        mSubs = ArrayList()
        mSegmentParser = YouTubeOtfSegmentParser(true)

        initXmlSerializer()
    }

    private fun initXmlSerializer() {
        mXmlSerializer = Xml.newSerializer()
        mWriter = StringWriter()

        setOutput(mXmlSerializer, mWriter)

        startDocument(mXmlSerializer)
        mXmlSerializer.setFeature("http://xmlpull.org/v1/doc/features.html#indent-output", true)
    }

    /**
     * The media's length, to the ms (e.g. PT1971.792S, see MediaItemFormatInfo#getMediaDurationMs()). Its whole seconds
     * (lengthSeconds, e.g. 1972) are past its end, where the player doesn't get ready
     */
    private fun getDurationParam(): String {
        val durationMs = mInfo.getMediaDurationMs()

        if (durationMs <= 0) {
            return String.format("PT%sS", mInfo.getLengthSeconds())
        }

        return String.format(Locale.US, "PT%d.%03dS", durationMs / 1_000, durationMs % 1_000)
    }

    private fun writePrologue() {
        val durationParam = getDurationParam()

        startTag("", "MPD")
        attribute("", "xmlns:xsi", "http://www.w3.org/2001/XMLSchema-instance")
        attribute("", "xmlns", "urn:mpeg:DASH:schema:MPD:2011")
        attribute("", "xmlns:yt", "http://youtube.com/yt/2012/10/10")
        attribute("", "xsi:schemaLocation", "urn:mpeg:DASH:schema:MPD:2011 DASH-MPD.xsd")
        attribute("", "minBufferTime", "PT1.500S")

        // https://docs.unified-streaming.com/documentation/live/configure-dynamic-mpd.html
        if (isLive()) {
            attribute("", "profiles", "urn:mpeg:dash:profile:isoff-on-demand:2011") // Better caching. Default is isoff-main.
            attribute("", "type", "dynamic")
            attribute("", "minimumUpdatePeriod", "P100Y") // no refresh (there is no dash url)
        } else {
            attribute("", "profiles", "urn:mpeg:dash:profile:isoff-on-demand:2011")
            attribute("", "type", "static")
            attribute("", "mediaPresentationDuration", durationParam)
        }

        startTag("", "Period")

        if (isLive()) {
            // yt:segmentIngestTime="2019-01-06T17:55:24.836"
            attribute("", "start", "PT0S") // mandatory attr
        } else {
            attribute("", "duration", durationParam)
        }
    }

    private fun writeEpilogue() {
        endTag("", "Period")
        endTag("", "MPD")
        endDocument()
    }

    private fun writeMediaTags() {
        if (isLive()) {
            writeLiveHeaderSegmentList()
        }

        // MXPlayer fix: write high quality formats first
        writeMediaTagsForGroup(mMP4Videos)
        writeMediaTagsForGroup(mWEBMVideos)

        for (formats in mMP4Audios.values) {
            writeMediaTagsForGroup(formats)
        }

        for (formats in mWEBMAudios.values) {
            writeMediaTagsForGroup(formats)
        }

        writeMediaTagsForGroup(mSubs)
    }

    private fun writeLiveHeaderSegmentList() {
        // Live header segment list is not written: the player reads it from the media's own template
    }

    private fun writeMediaTagsForGroup(subs: List<MediaSubtitle>) {
        if (subs.isEmpty()) {
            return
        }

        for (sub in subs) {
            writeMediaListPrologue(sub)

            writeMediaFormatTag(sub)

            writeMediaListEpilogue()
        }
    }

    private fun writeMediaTagsForGroup(items: Set<MediaFormat>) {
        if (items.isEmpty()) {
            return
        }

        val filtered = filterOtfItems(items)

        if (filtered.isEmpty()) {
            return
        }

        val firstItem = filtered[0]

        writeMediaListPrologue((mId++).toString(), MediaFormatUtils.extractMimeType(firstItem), firstItem.getLanguage())

        // Representation
        for (item in filtered) {
            if (mLimitVideoCodec != null && isVideo(item) && item.getMimeType()?.contains(mLimitVideoCodec!!) != true) {
                continue
            }

            if (mLimitAudioCodec != null && isAudio(item) && item.getMimeType()?.contains(mLimitAudioCodec!!) != true) {
                continue
            }

            if (item.getGlobalSegmentList() != null) {
                writeGlobalSegmentList(item)
                continue
            }

            writeMediaFormatTag(item)
        }

        writeMediaListEpilogue()
    }

    private fun writeGlobalSegmentList(format: MediaFormat) {
        startTag("", "SegmentList")

        attribute("", "startNumber", "0")
        attribute("", "timescale", "1000")

        startTag("", "SegmentTimeline")

        // SegmentURL tag
        for (segment in format.getGlobalSegmentList()!!) {
            startTag("", "S")
            attribute("", "d", segment)
            endTag("", "S")
        }

        endTag("", "SegmentTimeline")

        endTag("", "SegmentList")
    }

    private fun attribute(namespace: String, name: String, value: String?): XmlSerializer {
        if (value == null) {
            return mXmlSerializer
        }

        try {
            return mXmlSerializer.attribute(namespace, name, value)
        } catch (e: IOException) {
            throw IllegalStateException(e)
        }
    }

    private fun startTag(namespace: String, name: String): XmlSerializer {
        try {
            return mXmlSerializer.startTag(namespace, name)
        } catch (e: IOException) {
            throw IllegalStateException(e)
        }
    }

    private fun setOutput(xmlSerializer: XmlSerializer, writer: StringWriter) {
        try {
            xmlSerializer.setOutput(writer)
        } catch (e: IOException) {
            throw IllegalStateException(e)
        }
    }

    private fun startDocument(xmlSerializer: XmlSerializer) {
        try {
            xmlSerializer.startDocument("UTF-8", true)
        } catch (e: IOException) {
            throw IllegalStateException(e)
        }
    }

    private fun endDocument() {
        try {
            mXmlSerializer.endDocument()
        } catch (e: IOException) {
            throw IllegalStateException(e)
        }
    }

    private fun endTag(namespace: String, name: String) {
        try {
            mXmlSerializer.endTag(namespace, name)
        } catch (e: IOException) {
            throw IllegalStateException(e)
        }
    }

    private fun writeMediaListPrologue(id: String, mimeType: String?, language: String?) {
        startTag("", "AdaptationSet")
        attribute("", "id", id)
        attribute("", "mimeType", mimeType)
        if (language != null) {
            attribute("", "lang", language)
        }
        attribute("", "subsegmentAlignment", "true")

        startTag("", "Role")
        attribute("", "schemeIdUri", "urn:mpeg:DASH:role:2011")
        attribute("", "value", "main")
        endTag("", "Role")
    }

    private fun writeMediaListPrologue(sub: MediaSubtitle) {
        val id = (mId++).toString()

        startTag("", "AdaptationSet")
        attribute("", "id", id)
        attribute("", "mimeType", sub.getMimeType())
        attribute("", "lang", if (sub.getName() == null) sub.getLanguageCode() else sub.getName())

        startTag("", "Role")
        attribute("", "schemeIdUri", "urn:mpeg:DASH:role:2011")
        attribute("", "value", "subtitle")
        endTag("", "Role")

        // In the language the video was made in: the player's track takes the main role (C.ROLE_FLAG_MAIN, see MediaSubtitle#isOriginal).
        // An Accessibility, not a Role: a main Role also makes the track a default one, and ExoPlayer shows that by itself when the
        // app selects none (subtitles off).
        if (sub.isOriginal()) {
            startTag("", "Accessibility")
            attribute("", "schemeIdUri", "urn:mpeg:DASH:role:2011")
            attribute("", "value", "main")
            endTag("", "Accessibility")
        }

        // The same, for the auto-generated subtitles: the alternate role (C.ROLE_FLAG_ALTERNATE, see MediaSubtitle#isOriginalAuto)
        if (sub.isOriginalAuto()) {
            startTag("", "Accessibility")
            attribute("", "schemeIdUri", "urn:mpeg:DASH:role:2011")
            attribute("", "value", "alternate")
            endTag("", "Accessibility")
        }

        // An auto-dub's transcript: the dub role (C.ROLE_FLAG_DUB, see MediaSubtitle#isAutoDub)
        if (sub.isAutoDub()) {
            startTag("", "Accessibility")
            attribute("", "schemeIdUri", "urn:mpeg:DASH:role:2011")
            attribute("", "value", "dub")
            endTag("", "Accessibility")
        }
    }

    private fun writeMediaListEpilogue() {
        endTag("", "AdaptationSet")
    }

    override fun append(mediaItem: MediaFormat) {
        if (!MediaFormatUtils.checkMediaUrl(mediaItem)) {
            Log.e(TAG, "Media item doesn't contain required url field!")
            return
        }

        // NOTE: FORMAT_STREAM_TYPE_OTF not supported
        if (!MediaFormatUtils.isDash(mediaItem)) {
            return
        }

        //fixOTF(mediaItem);

        var placeholder: MutableSet<MediaFormat>? = null
        val mimeType = MediaFormatUtils.extractMimeType(mediaItem)
        if (mimeType != null) {
            when (mimeType) {
                MediaFormatUtils.MIME_MP4_VIDEO -> placeholder = mMP4Videos
                MediaFormatUtils.MIME_WEBM_VIDEO -> placeholder = mWEBMVideos
                MediaFormatUtils.MIME_MP4_AUDIO -> placeholder = getMP4Audios(mediaItem.getLanguage())
                MediaFormatUtils.MIME_WEBM_AUDIO -> placeholder = getWEBMAudios(mediaItem.getLanguage())
            }
        }

        if (placeholder != null) {
            placeholder.add(mediaItem) // NOTE: reverse order
        }
    }

    override fun append(subs: List<MediaSubtitle>) {
        mSubs.addAll(subs)
    }

    override fun append(sub: MediaSubtitle) {
        mSubs.add(sub)
    }

    private fun writeMediaFormatTag(format: MediaFormat) {
        startTag("", "Representation")

        attribute("", "id", createRepresentationId(format))
        attribute("", "codecs", MediaFormatUtils.extractCodecs(format))
        attribute("", "startWithSAP", "1")
        attribute("", "bandwidth", format.getBitrate())

        if (isVideo(format)) {
            // video attrs
            attribute("", "width", format.getWidth().toString())
            attribute("", "height", format.getHeight().toString())
            attribute("", "maxPlayoutRate", "1")
            attribute("", "frameRate", format.getFps())
        } else {
            // audio attrs
            attribute("", "audioSamplingRate", ITagUtils.getAudioRateByTag(format.getITag()))
        }

        if (format.isOtf()) {
            writeOtfSegmentTemplate(format)
        } else {
            startTag("", "BaseURL")

            val contentLength = format.getClen()

            if (contentLength != null && contentLength != NULL_CONTENT_LENGTH) {
                attribute("", "yt:contentLength", contentLength)
            }

            text(format.getUrl())

            endTag("", "BaseURL")
        }

        // SegmentList tag
        if (isLive()) {
            writeLiveMediaSegmentList(format)
        } else if (format.getSegmentUrlList() != null) {
            writeSegmentList(format)
        } else if (format.getIndex() != null &&
            format.getIndex() != NULL_INDEX_RANGE
        ) { // json format fix: index is null
            writeSegmentBase(format)
        }

        endTag("", "Representation")
    }

    /**
     * Copies of the same itag differ only by their suffixes: "-vb" (voice boost) and "-drc".<br/>
     * "-drc" stays last, the player detects it as an id ending.
     */
    private fun createRepresentationId(format: MediaFormat): String {
        var id = format.getITag()

        if (format.isVb()) {
            id += "-vb"
        }

        if (format.isDrc()) {
            id += "-drc"
        }

        return id
    }

    private fun writeSegmentBase(item: MediaFormat) {
        // SegmentBase
        startTag("", "SegmentBase")

        val index = item.getIndex()

        if (index != null) {
            attribute("", "indexRange", index)
            attribute("", "indexRangeExact", "true")
        }

        startTag("", "Initialization")

        attribute("", "range", item.getInit())

        endTag("", "Initialization")

        endTag("", "SegmentBase")
    }

    private fun writeSegmentList(item: MediaFormat) {
        startTag("", "SegmentList")

        // Initialization tag
        val sourceUrl = item.getSourceUrl()

        if (sourceUrl != null) {
            startTag("", "Initialization")
            attribute("", "sourceURL", sourceUrl)
            endTag("", "Initialization")
        }

        // SegmentURL tag
        for (url in item.getSegmentUrlList()!!) {
            startTag("", "SegmentURL")
            attribute("", "media", url)
            endTag("", "SegmentURL")
        }

        endTag("", "SegmentList")
    }

    private fun writeLiveMediaSegmentList(format: MediaFormat) {
        // Last segment index:
        // https://docs.aws.amazon.com/mediapackage/latest/ug/segtemp-format-duration.html#how-stemp-dur-works
        // ((wall clock time - availabilityStartTime ) / (duration / timescale )) + startNumber

        val unitsPerSecond = 1_000_000

        // Present on live streams only.
        var segmentDurationUs = mInfo.getSegmentDurationUs()

        if (segmentDurationUs <= 0) {
            // Inaccurate. Present on past (!) live streams.
            segmentDurationUs = format.getTargetDurationSec() * 1_000_000
        }

        var lengthSeconds = Integer.parseInt(mInfo.getLengthSeconds()!!)

        if (mInfo.isLive() || lengthSeconds <= 0) {
            // For premiere streams (length > 0) or regular streams (length == 0) set window that exceeds normal limits - 48hrs
            lengthSeconds = MAX_DURATION_SEC
        }

        // To make long streams (12hrs) seekable we should decrease size of the segment a bit
        val segmentDurationUnits = (segmentDurationUs * unitsPerSecond.toLong() / 1_000_000).toInt()
        val segmentCount = Math.ceil(lengthSeconds * unitsPerSecond.toDouble() / segmentDurationUnits).toInt()
        // The start segment's media time: the samples' times less it are the timeline's (see MediaItemFormatInfo#getStartSegmentTimeUs)
        val startSegmentTimeUs = mInfo.getStartSegmentTimeUs()
        // The units are microseconds (unitsPerSecond): not scaled, the product overflows on a long stream (20 million s)
        val offsetUnits = if (startSegmentTimeUs >= 0) startSegmentTimeUs else segmentDurationUnits.toLong() * mInfo.getStartSegmentNum()

        val segmentDurationUnitsStr = segmentDurationUnits.toString()
        // Use offset to sync player timeline with MPD timeline!!!
        val offsetUnitsStr = offsetUnits.toString()

        startTag("", "SegmentTemplate")

        attribute("", "duration", segmentDurationUnitsStr) // segment duration in units (could be safely omitted)
        attribute("", "timescale", unitsPerSecond.toString()) // units per second
        attribute("", "media", format.getUrl() + "&sq=\$Number\$")
        attribute("", "startNumber", mInfo.getStartSegmentNum().toString())
        // Used in SegmentBase, SegmentTemplate or BaseURL
        attribute("", "presentationTimeOffset", offsetUnitsStr) // in units

        // https://www.unified-streaming.com/blog/stop-numbering-underappreciated-power-dashs-segmenttimeline
        //  <SegmentTimeline>
        //    <S t="0" d="180000" r="394"/>
        //  </SegmentTimeline>

        startTag("", "SegmentTimeline")

        startTag("", "S") // segment set

        attribute("", "t", offsetUnitsStr) // start time (units)
        attribute("", "d", segmentDurationUnitsStr) // duration (units)
        attribute("", "r", segmentCount.toString()) // repeat counts (number of segments)

        endTag("", "S")

        endTag("", "SegmentTimeline")

        endTag("", "SegmentTemplate")
    }

    private fun writeMediaFormatTag(sub: MediaSubtitle) {
        val bandwidth = "268"

        startTag("", "Representation")

        attribute("", "id", mId.toString())

        attribute("", "bandwidth", bandwidth)

        attribute("", "codecs", sub.getCodecs())

        startTag("", "BaseURL")

        text(sub.getBaseUrl())

        endTag("", "BaseURL")

        endTag("", "Representation")
    }

    private fun isVideo(item: MediaFormat): Boolean {
        return item.getWidth() > 0 && item.getHeight() > 0
    }

    private fun isAudio(item: MediaFormat): Boolean {
        return item.getMimeType() != null && item.getMimeType()!!.contains("audio")
    }

    private fun text(url: String?): XmlSerializer {
        try {
            return mXmlSerializer.text(url)
        } catch (e: IOException) {
            throw IllegalStateException(e)
        }
    }

    /**
     * Ensures that required fields are set. If no, initialize them or throw an exception.
     *
     * Required fields are:
     *
     * [MediaItemFormatInfo.getLengthSeconds]
     */
    private fun ensureRequiredFieldsAreSet(): Boolean {
        return ensureLengthIsSet()
    }

    /**
     * MPD file is not valid without duration
     */
    private fun ensureLengthIsSet(): Boolean {
        if (mInfo.getLengthSeconds() == null) {
            Log.e(TAG, "FormatInfo doesn't contain duration")
            return false
        }

        return true
    }

    override fun build(): InputStream? {
        if (!mInfo.containsDashFormats()) {
            return null
        }

        if (ensureRequiredFieldsAreSet()) {
            writePrologue()

            writeMediaTags()

            writeEpilogue()

            return FileHelpers.toStream(mWriter.toString())
        }

        return null
    }

    override fun isEmpty(): Boolean {
        return (mMP4Videos.isEmpty() && mWEBMVideos.isEmpty() &&
                mMP4Audios.isEmpty() && mWEBMAudios.isEmpty()) || !ensureRequiredFieldsAreSet()
    }

    override fun isDynamic(): Boolean {
        return isLive()
    }

    override fun limitVideoCodec(codec: String?) {
        mLimitVideoCodec = codec
    }

    override fun limitAudioCodec(codec: String?) {
        mLimitAudioCodec = codec
    }

    private fun isLive(): Boolean {
        for (item in mMP4Videos) {
            return MediaFormatUtils.isLiveMedia(item)
        }

        for (item in mWEBMVideos) {
            return MediaFormatUtils.isLiveMedia(item)
        }

        return false
    }

    private fun writeOtfSegmentTemplate(item: MediaFormat) {
        //<SegmentTemplate timescale="90000" media="&sq=$Number$" startNumber="0">
        //  <SegmentTimeline>
        //    <S t="0" d="180000" r="394"/>
        //    <S t="71100000" d="46800" r="0"/>
        //  </SegmentTimeline>
        //</SegmentTemplate>

        val segments = mSegmentParser.parse(item.getOtfInitUrl())

        writeOtfSegmentTemplate(item.getOtfTemplateUrl(), item.getOtfInitUrl(), "1", segments)
    }

    private fun writeOtfSegmentTemplate(mediaUrl: String?, initUrl: String?, startNumber: String, segments: List<OtfSegment>?) {
        if (segments != null && segments.isNotEmpty()) {
            startTag("", "SegmentTemplate")

            attribute("", "timescale", "1000") // units per second
            attribute("", "media", mediaUrl)
            attribute("", "initialization", initUrl)
            attribute("", "startNumber", startNumber)

            writeOtfSegmentTimeline(segments)

            endTag("", "SegmentTemplate")
        }
    }

    private fun writeOtfSegmentTimeline(segments: List<OtfSegment>?) {
        if (segments != null && segments.isNotEmpty()) {
            startTag("", "SegmentTimeline")

            var totalTime = 0

            for (segment in segments) {
                startTag("", "S") // segment set

                attribute("", "t", totalTime.toString()) // start time (units)
                attribute("", "d", segment.getDuration()) // duration (units)

                attribute("", "r", segment.getRepeatCount()) // repeat counts

                endTag("", "S")

                val segmentDuration = Integer.parseInt(segment.getDuration()!!)
                val segmentRepeatCount = Integer.parseInt(segment.getRepeatCount()) + 1 // index zero based

                totalTime += segmentRepeatCount * segmentDuration
            }

            endTag("", "SegmentTimeline")
        }
    }

    /**
     * Filter unplayable videos (init block is unavailable - youtube bug)
     */
    private fun filterOtfItems(items: Set<MediaFormat>): List<MediaFormat> {
        val result: MutableList<MediaFormat> = ArrayList()

        for (item in items) {
            if (item.isOtf() && mSegmentParser.parse(item.getOtfInitUrl()) == null) {
                continue
            }

            result.add(item)
        }

        return result
    }

    private fun getMP4Audios(language: String?): MutableSet<MediaFormat> {
        return getFormats(mMP4Audios, language)
    }

    private fun getWEBMAudios(language: String?): MutableSet<MediaFormat> {
        return getFormats(mWEBMAudios, language)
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
}
