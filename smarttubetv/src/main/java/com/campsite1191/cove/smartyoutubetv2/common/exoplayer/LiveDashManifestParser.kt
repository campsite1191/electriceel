package com.campsite1191.cove.smartyoutubetv2.common.exoplayer

import android.net.Uri
import androidx.media3.common.C
import androidx.media3.exoplayer.dash.DashSegmentIndex
import androidx.media3.exoplayer.dash.manifest.DashManifest
import androidx.media3.exoplayer.dash.manifest.DashManifestParser
import androidx.media3.exoplayer.dash.manifest.RangedUri
import androidx.media3.exoplayer.dash.manifest.Representation
import androidx.media3.exoplayer.dash.manifest.Representation.MultiSegmentRepresentation
import androidx.media3.exoplayer.dash.manifest.SegmentBase.SegmentList
import androidx.media3.exoplayer.dash.manifest.SegmentBase.SegmentTimelineElement
import com.campsite1191.cove.sharedutils.helpers.Helpers
import java.io.IOException
import java.io.InputStream

/**
 * Supported ExoPlayer versions: 2.10.6
 */
class LiveDashManifestParser : DashManifestParser() {
    private var oldManifest: DashManifest? = null
    private var oldSegmentNum = 0L

    override fun parse(uri: Uri, inputStream: InputStream): DashManifest {
        val manifest = super.parse(uri, inputStream)

        appendManifest(manifest)

        return checkNotNull(oldManifest)
    }

    private fun appendManifest(newManifest: DashManifest?) {
        if (newManifest == null) {
            return
        }

        // Optimize ram usage on short streams (< 2 hours)
        if (getFirstSegmentNum(newManifest) == 0L) { // Short stream. No need to do something special.
            oldManifest = newManifest
            // Below line will be needed later (> 2 hours), when the stream no longer starts from 0 segment
            oldSegmentNum = getLastSegmentNum(newManifest)
            return
        }

        // Even 4+ hours streams could have different length.
        // So, we should take into account last segment num instead of first one.
        val newSegmentNum = getLastSegmentNum(newManifest)
        val currentManifest = oldManifest

        if (currentManifest == null) {
            val newPeriod = newManifest.getPeriod(0)
            Helpers.setField(newPeriod, "startMs", 0)
            oldSegmentNum = newSegmentNum

            for (i in newPeriod.adaptationSets.indices) {
                for (j in newPeriod.adaptationSets[i].representations.indices) {
                    val representation = newPeriod.adaptationSets[i].representations[j] as MultiSegmentRepresentation
                    val newSegmentList = Helpers.getField(representation, "segmentBase") as SegmentList
                    Helpers.setField(newSegmentList, "presentationTimeOffset", 0)
                    Helpers.setField(newSegmentList, "startNumber", 0)
                }
            }

            oldManifest = newManifest

            return
        }

        val oldPeriod = currentManifest.getPeriod(0)
        val newPeriod = newManifest.getPeriod(0)

        for (i in oldPeriod.adaptationSets.indices) {
            for (j in oldPeriod.adaptationSets[i].representations.indices) {
                appendRepresentation(
                    oldPeriod.adaptationSets[i].representations[j],
                    newPeriod.adaptationSets[i].representations[j],
                    newSegmentNum - oldSegmentNum
                )
            }
        }

        oldSegmentNum = newSegmentNum
    }

    private fun appendRepresentation(
        oldRepresentation: Representation,
        newRepresentation: Representation,
        segmentNumShift: Long
    ) {
        if (segmentNumShift <= 0) {
            return
        }

        val oldMultiRepresentation = oldRepresentation as MultiSegmentRepresentation
        val newMultiRepresentation = newRepresentation as MultiSegmentRepresentation

        val oldSegmentList = Helpers.getField(oldMultiRepresentation, "segmentBase") as SegmentList
        val newSegmentList = Helpers.getField(newMultiRepresentation, "segmentBase") as SegmentList

        @Suppress("UNCHECKED_CAST")
        val oldMediaSegments = Helpers.getField(oldSegmentList, "mediaSegments") as MutableList<RangedUri>
        @Suppress("UNCHECKED_CAST")
        val newMediaSegments = Helpers.getField(newSegmentList, "mediaSegments") as List<RangedUri>

        oldMediaSegments.addAll(
            newMediaSegments.subList(newMediaSegments.size - segmentNumShift.toInt(), newMediaSegments.size)
        )

        @Suppress("UNCHECKED_CAST")
        val oldSegmentTimeline = Helpers.getField(oldSegmentList, "segmentTimeline") as MutableList<SegmentTimelineElement>

        // segmentTimeline is the same for all segments
        if (oldMediaSegments.size != oldSegmentTimeline.size) {
            val lastTimeline = oldSegmentTimeline[oldSegmentTimeline.size - 1]
            val lastTimelineDuration = Helpers.getField(lastTimeline, "duration") as Long
            val lastTimelineStartTime = Helpers.getField(lastTimeline, "startTime") as Long

            var i = 1L
            while (i <= segmentNumShift) {
                oldSegmentTimeline.add(
                    SegmentTimelineElement(lastTimelineStartTime + (lastTimelineDuration * i), lastTimelineDuration)
                )
                i++
            }
        }
    }

    private fun getFirstSegmentNum(manifest: DashManifest): Long {
        val dashSegmentIndex =
            manifest.getPeriod(0).adaptationSets[0].representations[0].getIndex()
        return checkNotNull(dashSegmentIndex).getFirstSegmentNum()
    }

    private fun getLastSegmentNum(manifest: DashManifest): Long {
        val dashSegmentIndex =
            checkNotNull(manifest.getPeriod(0).adaptationSets[0].representations[0].getIndex())
        return dashSegmentIndex.getFirstSegmentNum() +
            dashSegmentIndex.getSegmentCount(DashSegmentIndex.INDEX_UNBOUNDED.toLong()) - 1
    }
}
