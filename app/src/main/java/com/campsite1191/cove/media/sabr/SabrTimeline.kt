package com.campsite1191.cove.media.sabr

import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Timeline
import androidx.media3.common.util.Assertions
import androidx.media3.common.util.Util
import com.campsite1191.cove.media.sabr.manifest.Period
import com.campsite1191.cove.media.sabr.manifest.SabrManifest

internal class SabrTimeline(
    private val presentationStartTimeMs: Long,
    private val windowStartTimeMs: Long,
    private val firstPeriodId: Int,
    private val offsetInFirstPeriodUs: Long,
    private val windowDurationUs: Long,
    private val windowDefaultStartPositionUs: Long,
    private val manifest: SabrManifest,
    private val windowTag: Any?
) : Timeline() {
    override fun getPeriodCount(): Int {
        return manifest.getPeriodCount()
    }

    override fun getPeriod(
        periodIndex: Int,
        period: Timeline.Period,
        setIdentifiers: Boolean
    ): Timeline.Period {
        Assertions.checkIndex(periodIndex, 0, getPeriodCount())
        val id: Any? = if (setIdentifiers) manifest.getPeriod(periodIndex).id else null
        val uid: Any? = if (setIdentifiers) firstPeriodId + periodIndex else null
        return period.set(
            id, uid, 0, manifest.getPeriodDurationUs(periodIndex),
            Util.msToUs(manifest.getPeriod(periodIndex).startMs - manifest.getPeriod(0).startMs) - offsetInFirstPeriodUs
        )
    }

    override fun getWindowCount(): Int {
        return 1
    }

    override fun getWindow(
        windowIndex: Int,
        window: Timeline.Window,
        defaultPositionProjectionUs: Long
    ): Timeline.Window {
        Assertions.checkIndex(windowIndex, 0, 1)
        val windowDefaultStartPositionUs = getAdjustedWindowDefaultStartPositionUs(
            defaultPositionProjectionUs
        )
        val isDynamic = manifest.dynamic &&
                manifest.minUpdatePeriodMs != C.TIME_UNSET &&
                manifest.durationMs == C.TIME_UNSET
        val mediaItem = MediaItem.Builder().setTag(windowTag).build()
        val uid: Any = windowTag ?: manifest
        return window.set(
            uid,
            mediaItem,
            manifest,
            presentationStartTimeMs,
            windowStartTimeMs,
            0,
            /* isSeekable= */
            true,
            isDynamic,
            null,
            windowDefaultStartPositionUs,
            windowDurationUs,
            /* firstPeriodIndex= */
            0,
            /* lastPeriodIndex= */
            getPeriodCount() - 1,
            offsetInFirstPeriodUs
        )
    }

    override fun getIndexOfPeriod(uid: Any): Int {
        if (uid !is Int) {
            return C.INDEX_UNSET
        }
        val periodId = uid
        val periodIndex = periodId - firstPeriodId
        return if (periodIndex < 0 || periodIndex >= getPeriodCount()) C.INDEX_UNSET else periodIndex
    }

    private fun getAdjustedWindowDefaultStartPositionUs(defaultPositionProjectionUs: Long): Long {
        var windowDefaultStartPositionUs = this.windowDefaultStartPositionUs
        if (!manifest.dynamic) {
            return windowDefaultStartPositionUs
        }
        if (defaultPositionProjectionUs > 0) {
            windowDefaultStartPositionUs += defaultPositionProjectionUs
            if (windowDefaultStartPositionUs > windowDurationUs) {
                // The projection takes us beyond the end of the live window.
                return C.TIME_UNSET
            }
        }
        // Attempt to snap to the start of the corresponding video segment.
        var periodIndex = 0
        var defaultStartPositionInPeriodUs = offsetInFirstPeriodUs + windowDefaultStartPositionUs
        var periodDurationUs = manifest.getPeriodDurationUs(periodIndex)
        while (periodIndex < manifest.getPeriodCount() - 1 &&
            defaultStartPositionInPeriodUs >= periodDurationUs
        ) {
            defaultStartPositionInPeriodUs -= periodDurationUs
            periodIndex++
            periodDurationUs = manifest.getPeriodDurationUs(periodIndex)
        }
        val period = manifest.getPeriod(periodIndex)
        val videoAdaptationSetIndex = period.getAdaptationSetIndex(C.TRACK_TYPE_VIDEO)
        if (videoAdaptationSetIndex == C.INDEX_UNSET) {
            // No video adaptation set for snapping.
            return windowDefaultStartPositionUs
        }
        // If there are multiple video adaptation sets with unaligned segments, the initial time may
        // not correspond to the start of a segment in both, but this is an edge case.

        val startTimeUs = 0L // TODO: calc SABR start time

        return windowDefaultStartPositionUs + startTimeUs - defaultStartPositionInPeriodUs
    }

    override fun getUidOfPeriod(periodIndex: Int): Any {
        Assertions.checkIndex(periodIndex, 0, getPeriodCount())
        return firstPeriodId + periodIndex
    }
}

internal class PeriodSeekInfo private constructor(
    val isIndexExplicit: Boolean,
    val availableStartTimeUs: Long,
    val availableEndTimeUs: Long
) {
    companion object {
        fun createPeriodSeekInfo(period: Period, durationUs: Long): PeriodSeekInfo {
            val adaptationSetCount = period.adaptationSets.size
            var availableStartTimeUs = 0L
            var availableEndTimeUs = Long.MAX_VALUE
            var isIndexExplicit = false
            var seenEmptyIndex = false

            var haveAudioVideoAdaptationSets = false
            for (i in 0 until adaptationSetCount) {
                val type = period.adaptationSets[i].type
                if (type == C.TRACK_TYPE_AUDIO || type == C.TRACK_TYPE_VIDEO) {
                    haveAudioVideoAdaptationSets = true
                    break
                }
            }

            for (i in 0 until adaptationSetCount) {
                val adaptationSet = period.adaptationSets[i]
                // Exclude text adaptation sets from duration calculations, if we have at least one audio
                // or video adaptation set. See: https://github.com/google/ExoPlayer/issues/4029
                if (haveAudioVideoAdaptationSets && adaptationSet.type == C.TRACK_TYPE_TEXT) {
                    continue
                }

                // NOTE: In SABR the index always null because segments fetched dynamically
                val index = adaptationSet.representations[0].getIndex()
                if (index == null) {
                    return PeriodSeekInfo(true, 0, durationUs)
                }
                isIndexExplicit = isIndexExplicit or index.isExplicit()
                val segmentCount = index.getSegmentCount(durationUs)
                if (segmentCount == 0) {
                    seenEmptyIndex = true
                    availableStartTimeUs = 0
                    availableEndTimeUs = 0
                } else if (!seenEmptyIndex) {
                    val firstSegmentNum = index.getFirstSegmentNum()
                    val adaptationSetAvailableStartTimeUs = index.getTimeUs(firstSegmentNum)
                    availableStartTimeUs = Math.max(availableStartTimeUs, adaptationSetAvailableStartTimeUs)
                    if (segmentCount != SabrSegmentIndex.INDEX_UNBOUNDED) {
                        val lastSegmentNum = firstSegmentNum + segmentCount - 1
                        val adaptationSetAvailableEndTimeUs = index.getTimeUs(lastSegmentNum) +
                                index.getDurationUs(lastSegmentNum, durationUs)
                        availableEndTimeUs = Math.min(availableEndTimeUs, adaptationSetAvailableEndTimeUs)
                    }
                }
            }
            return PeriodSeekInfo(isIndexExplicit, availableStartTimeUs, availableEndTimeUs)
        }
    }
}
