/*
 * Copyright (C) 2017 The Android Open Source Project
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

import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.util.Util
import androidx.media3.decoder.DecoderInputBuffer
import androidx.media3.exoplayer.FormatHolder
import androidx.media3.exoplayer.source.SampleStream
import androidx.media3.extractor.metadata.emsg.EventMessageEncoder
import com.liskovsoft.smartyoutubetv2.sabr.manifest.EventStream
import java.io.IOException

/**
 * A [SampleStream] consisting of serialized [androidx.media3.extractor.metadata.emsg.EventMessage]s read from an
 * [EventStream].
 */
internal class EventSampleStream(
    private val upstreamFormat: Format,
    eventStream: EventStream,
    appendable: Boolean
) : SampleStream {
    private val eventMessageEncoder: EventMessageEncoder = EventMessageEncoder()

    private var eventTimesUs: LongArray
    private var eventStreamAppendable: Boolean = false
    private var eventStream: EventStream

    private var isFormatSentDownstream: Boolean = false
    private var currentIndex: Int = 0
    private var pendingSeekPositionUs: Long

    init {
        this.eventStream = eventStream
        pendingSeekPositionUs = C.TIME_UNSET
        eventTimesUs = eventStream.presentationTimesUs
        updateEventStream(eventStream, appendable)
    }

    fun eventStreamId(): String {
        return eventStream.id()
    }

    fun updateEventStream(eventStream: EventStream, eventStreamAppendable: Boolean) {
        val lastReadPositionUs = if (currentIndex == 0) C.TIME_UNSET else eventTimesUs[currentIndex - 1]

        this.eventStreamAppendable = eventStreamAppendable
        this.eventStream = eventStream
        this.eventTimesUs = eventStream.presentationTimesUs

        if (pendingSeekPositionUs != C.TIME_UNSET) {
            seekToUs(pendingSeekPositionUs)
        } else if (lastReadPositionUs != C.TIME_UNSET) {
            currentIndex = Util.binarySearchCeil(
                eventTimesUs, lastReadPositionUs, /* inclusive= */ false, /* stayInBounds= */ false
            )
        }
    }

    /**
     * Seeks to the specified position in microseconds.
     *
     * @param positionUs The seek position in microseconds.
     */
    fun seekToUs(positionUs: Long) {
        currentIndex = Util.binarySearchCeil(
            eventTimesUs, positionUs, /* inclusive= */ true, /* stayInBounds= */ false
        )
        val isPendingSeek = eventStreamAppendable && currentIndex == eventTimesUs.size
        pendingSeekPositionUs = if (isPendingSeek) positionUs else C.TIME_UNSET
    }

    override fun isReady(): Boolean {
        return true
    }

    @Throws(IOException::class)
    override fun maybeThrowError() {
        // Do nothing.
    }

    override fun readData(formatHolder: FormatHolder, buffer: DecoderInputBuffer, readFlags: Int): Int {
        if ((readFlags and SampleStream.FLAG_REQUIRE_FORMAT) != 0 || !isFormatSentDownstream) {
            formatHolder.format = upstreamFormat
            isFormatSentDownstream = true
            return C.RESULT_FORMAT_READ
        }

        if (currentIndex == eventTimesUs.size) {
            return if (!eventStreamAppendable) {
                buffer.setFlags(C.BUFFER_FLAG_END_OF_STREAM)
                C.RESULT_BUFFER_READ
            } else {
                C.RESULT_NOTHING_READ
            }
        }

        val sampleIndex = currentIndex++
        val serializedEvent = eventMessageEncoder.encode(eventStream.events[sampleIndex])

        return if (serializedEvent != null) {
            buffer.ensureSpaceForWrite(serializedEvent.size)
            buffer.setFlags(C.BUFFER_FLAG_KEY_FRAME)
            buffer.data!!.put(serializedEvent)
            buffer.timeUs = eventTimesUs[sampleIndex]
            C.RESULT_BUFFER_READ
        } else {
            C.RESULT_NOTHING_READ
        }
    }

    override fun skipData(positionUs: Long): Int {
        val newIndex = Math.max(currentIndex, Util.binarySearchCeil(eventTimesUs, positionUs, true, false))
        val skipped = newIndex - currentIndex
        currentIndex = newIndex
        return skipped
    }
}
