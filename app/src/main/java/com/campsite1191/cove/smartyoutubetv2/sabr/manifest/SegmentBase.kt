/*
 * Copyright (C) 2016 The Android Open Source Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package com.campsite1191.cove.smartyoutubetv2.sabr.manifest

import androidx.media3.common.C
import androidx.media3.common.util.Util
import com.campsite1191.cove.smartyoutubetv2.sabr.SabrSegmentIndex

/**
 * An approximate representation of a SegmentBase manifest element.
 */
open class SegmentBase(
    @JvmField internal val initialization: RangedUri?,
    @JvmField internal val timescale: Long,
    @JvmField internal val presentationTimeOffset: Long
) {
    /**
     * Returns the [RangedUri] defining the location of initialization data for a given
     * representation, or null if no initialization data exists.
     *
     * @param representation The [Representation] for which initialization data is required.
     * @return A [RangedUri] defining the location of the initialization data, or null.
     */
    open fun getInitialization(representation: Representation): RangedUri? {
        return initialization
    }

    /**
     * Returns the presentation time offset, in microseconds.
     */
    open fun getPresentationTimeOffsetUs(): Long {
        return Util.scaleLargeTimestamp(presentationTimeOffset, C.MICROS_PER_SECOND, timescale)
    }

    /**
     * A [SegmentBase] that defines a single segment.
     */
    class SingleSegmentBase(
        initialization: RangedUri?,
        timescale: Long,
        presentationTimeOffset: Long,
        @JvmField internal val indexStart: Long,
        @JvmField internal val indexLength: Long
    ) : SegmentBase(initialization, timescale, presentationTimeOffset) {
        constructor() : this(null, 1, 0, 0, 0)

        fun getIndex(): RangedUri? {
            return if (indexLength <= 0) null else RangedUri(null, indexStart, indexLength)
        }
    }

    /**
     * A [SegmentBase] that consists of multiple segments.
     */
    abstract class MultiSegmentBase(
        initialization: RangedUri?,
        timescale: Long,
        presentationTimeOffset: Long,
        @JvmField internal val startNumber: Long,
        @JvmField internal val duration: Long,
        @JvmField internal val segmentTimeline: List<SegmentTimelineElement>?
    ) : SegmentBase(initialization, timescale, presentationTimeOffset) {
        /** @see SabrSegmentIndex.getSegmentNum */
        open fun getSegmentNum(timeUs: Long, periodDurationUs: Long): Long {
            val firstSegmentNum = getFirstSegmentNum()
            val segmentCount = getSegmentCount(periodDurationUs).toLong()

            if (segmentCount == 0L) {
                return firstSegmentNum
            }

            if (segmentTimeline == null) {
                // All segments are of equal duration (with the possible exception of the last one).
                val durationUs = (duration * C.MICROS_PER_SECOND) / timescale
                val segmentNum = startNumber + timeUs / durationUs
                // Ensure we stay within bounds.
                return if (segmentNum < firstSegmentNum) firstSegmentNum
                else if (segmentCount == SabrSegmentIndex.INDEX_UNBOUNDED.toLong()) segmentNum
                else Math.min(segmentNum, firstSegmentNum + segmentCount - 1)
            } else {
                // The index cannot be unbounded. Identify the segment using binary search.
                var lowIndex = firstSegmentNum
                var highIndex = firstSegmentNum + segmentCount - 1

                while (lowIndex <= highIndex) {
                    val midIndex = lowIndex + (highIndex - lowIndex) / 2
                    val midTimeUs = getSegmentTimeUs(midIndex)

                    if (midTimeUs < timeUs) {
                        lowIndex = midIndex + 1
                    } else if (midTimeUs > timeUs) {
                        highIndex = midIndex - 1
                    } else {
                        return midIndex
                    }
                }

                return if (lowIndex == firstSegmentNum) lowIndex else highIndex
            }
        }

        /** @see SabrSegmentIndex.getDurationUs */
        fun getSegmentDurationUs(sequenceNumber: Long, periodDurationUs: Long): Long {
            if (segmentTimeline != null) {
                val duration = segmentTimeline[(sequenceNumber - startNumber).toInt()].duration
                return (duration * C.MICROS_PER_SECOND) / timescale
            } else {
                val segmentCount = getSegmentCount(periodDurationUs)
                return if (segmentCount != SabrSegmentIndex.INDEX_UNBOUNDED &&
                    sequenceNumber == getFirstSegmentNum() + segmentCount - 1
                ) {
                    periodDurationUs - getSegmentTimeUs(sequenceNumber)
                } else {
                    (duration * C.MICROS_PER_SECOND) / timescale
                }
            }
        }

        /** @see SabrSegmentIndex.getTimeUs */
        fun getSegmentTimeUs(sequenceNumber: Long): Long {
            val unscaledSegmentTime: Long

            if (segmentTimeline != null) {
                unscaledSegmentTime =
                    segmentTimeline[(sequenceNumber - startNumber).toInt()].startTime -
                            presentationTimeOffset
            } else {
                unscaledSegmentTime = (sequenceNumber - startNumber) * duration
            }

            return Util.scaleLargeTimestamp(unscaledSegmentTime, C.MICROS_PER_SECOND, timescale)
        }

        /**
         * Returns a [RangedUri] defining the location of a segment for the given index in the
         * given representation.
         *
         * @see SabrSegmentIndex.getSegmentUrl
         */
        abstract fun getSegmentUrl(representation: Representation, index: Long): RangedUri

        /** @see SabrSegmentIndex.getFirstSegmentNum */
        open fun getFirstSegmentNum(): Long {
            return startNumber
        }

        /**
         * @see SabrSegmentIndex.getSegmentCount
         */
        abstract fun getSegmentCount(periodDurationUs: Long): Int

        /**
         * @see SabrSegmentIndex.isExplicit
         */
        open fun isExplicit(): Boolean {
            return segmentTimeline != null
        }
    }

    /**
     * A [MultiSegmentBase] that uses a SegmentList to define its segments.
     */
    class SegmentList(
        initialization: RangedUri?,
        timescale: Long,
        presentationTimeOffset: Long,
        startNumber: Long,
        duration: Long,
        segmentTimeline: List<SegmentTimelineElement>?,
        @JvmField internal val mediaSegments: List<RangedUri>
    ) : MultiSegmentBase(
        initialization, timescale, presentationTimeOffset, startNumber, duration, segmentTimeline
    ) {
        override fun getSegmentUrl(representation: Representation, sequenceNumber: Long): RangedUri {
            return mediaSegments[(sequenceNumber - startNumber).toInt()]
        }

        override fun getSegmentCount(periodDurationUs: Long): Int {
            return mediaSegments.size
        }

        override fun isExplicit(): Boolean {
            return true
        }
    }

    /**
     * A [MultiSegmentBase] that uses a SegmentTemplate to define its segments.
     */
    class SegmentTemplate(
        initialization: RangedUri?,
        timescale: Long,
        presentationTimeOffset: Long,
        startNumber: Long,
        @JvmField internal val endNumber: Long,
        duration: Long,
        segmentTimeline: List<SegmentTimelineElement>?,
        @JvmField internal val initializationTemplate: UrlTemplate?,
        @JvmField internal val mediaTemplate: UrlTemplate
    ) : MultiSegmentBase(
        initialization,
        timescale,
        presentationTimeOffset,
        startNumber,
        duration,
        segmentTimeline
    ) {
        override fun getInitialization(representation: Representation): RangedUri? {
            return if (initializationTemplate != null) {
                val urlString = initializationTemplate.buildUri(
                    representation.format.id, 0,
                    representation.format.bitrate, 0
                )
                RangedUri(urlString, 0, C.LENGTH_UNSET.toLong())
            } else {
                super.getInitialization(representation)
            }
        }

        override fun getSegmentUrl(representation: Representation, sequenceNumber: Long): RangedUri {
            val time: Long

            if (segmentTimeline != null) {
                time = segmentTimeline[(sequenceNumber - startNumber).toInt()].startTime
            } else {
                time = (sequenceNumber - startNumber) * duration
            }

            val uriString = mediaTemplate.buildUri(
                representation.format.id, sequenceNumber,
                representation.format.bitrate, time
            )
            return RangedUri(uriString, 0, C.LENGTH_UNSET.toLong())
        }

        override fun getSegmentCount(periodDurationUs: Long): Int {
            return if (segmentTimeline != null) {
                segmentTimeline.size
            } else if (endNumber != C.INDEX_UNSET.toLong()) {
                (endNumber - startNumber + 1).toInt()
            } else if (periodDurationUs != C.TIME_UNSET) {
                val durationUs = (duration * C.MICROS_PER_SECOND) / timescale
                Util.ceilDivide(periodDurationUs, durationUs).toInt()
            } else {
                SabrSegmentIndex.INDEX_UNBOUNDED
            }
        }
    }

    /**
     * Represents a timeline segment from the MPD's SegmentTimeline list.
     */
    class SegmentTimelineElement(
        /**
         * The start time of the element. The value in seconds is the division of this
         * value and the `timescale` of the enclosing element.
         */
        @JvmField internal val startTime: Long,
        /**
         * The duration of the element. The value in seconds is the division of this
         * value and the `timescale` of the enclosing element.
         */
        @JvmField internal val duration: Long
    )
}
