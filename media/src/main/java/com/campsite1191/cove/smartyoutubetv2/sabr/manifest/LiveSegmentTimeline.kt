package com.campsite1191.cove.smartyoutubetv2.sabr.manifest

import com.campsite1191.cove.smartyoutubetv2.sabr.manifest.SegmentBase.SegmentTimelineElement
import java.util.AbstractList
import java.util.RandomAccess

internal class LiveSegmentTimeline(
    private val startTime: Long,
    private val duration: Long,
    private val count: Int
) : AbstractList<SegmentTimelineElement>(), RandomAccess {
    override fun get(index: Int): SegmentTimelineElement {
        if (index < 0 || index >= count) {
            throw IndexOutOfBoundsException("Index: $index, size: $count")
        }

        return SegmentTimelineElement(startTime + index * duration, duration)
    }

    override val size: Int
        get() = count
}

