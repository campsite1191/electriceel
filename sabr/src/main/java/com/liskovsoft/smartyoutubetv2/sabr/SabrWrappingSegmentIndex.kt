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
package com.liskovsoft.smartyoutubetv2.sabr

import androidx.media3.extractor.ChunkIndex
import com.liskovsoft.smartyoutubetv2.sabr.manifest.RangedUri

/**
 * An implementation of {@link SabrSegmentIndex} that wraps a {@link ChunkIndex} parsed from a
 * media stream.
 */
class SabrWrappingSegmentIndex(
    private val chunkIndex: ChunkIndex,
    private val timeOffsetUs: Long
) : SabrSegmentIndex {
    override fun getFirstSegmentNum(): Long {
        return 0
    }

    override fun getSegmentCount(periodDurationUs: Long): Int {
        return chunkIndex.length
    }

    override fun getTimeUs(segmentNum: Long): Long {
        return chunkIndex.timesUs[segmentNum.toInt()] - timeOffsetUs
    }

    override fun getDurationUs(segmentNum: Long, periodDurationUs: Long): Long {
        return chunkIndex.durationsUs[segmentNum.toInt()]
    }

    override fun getSegmentUrl(segmentNum: Long): RangedUri {
        return RangedUri(
            null, chunkIndex.offsets[segmentNum.toInt()], chunkIndex.sizes[segmentNum.toInt()].toLong()
        )
    }

    override fun getSegmentNum(timeUs: Long, periodDurationUs: Long): Long {
        return chunkIndex.getChunkIndex(timeUs + timeOffsetUs).toLong()
    }

    override fun isExplicit(): Boolean {
        return true
    }
}
