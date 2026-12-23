package com.campsite1191.cove.media.sabr.parser

import androidx.core.view.isNotEmpty
import com.campsite1191.cove.media.sabr.parser.ump.UMPPart
import com.campsite1191.cove.media.sabr.parser.ump.UMPPartId
import com.campsite1191.cove.media.sabr.protos.videostreaming.MediaHeader

/**
 * What a response held, told for telling broken responses and init answers apart (see SabrStream#getPartTrail and
 * SabrStream#getInitResponseParts). On the loader's thread, as the parts are read.
 */
internal class ResponseDiagnostics {
    /**
     * The parts the response being read gave, the last PART_TRAIL_LENGTH of them (see #getPartTrail). On the loader's thread, as the
     * parts are read.
     */
    private val partTrailIds = IntArray(PART_TRAIL_LENGTH)
    private val partTrailSizes = IntArray(PART_TRAIL_LENGTH)
    private var partTrailCount = 0

    /**
     * Where the last part's header ended in its response, -1 before the first
     */
    private var partTrailPosition = -1L

    /**
     * Of an init request's response, the parts read so far (see #getInitResponseParts), null for another's. On the loader's thread.
     */
    private var initResponseParts: StringBuilder? = null

    /**
     * Of an init request's response, the media parts read since the last other part: told as one (see #getInitResponseParts)
     */
    private var initResponseMediaParts = 0
    private var initResponseMediaBytes = 0L

    fun onResponseStart(isInitRequest: Boolean) {
        initResponseParts = if (isInitRequest) StringBuilder() else null
        initResponseMediaParts = 0
        initResponseMediaBytes = 0
    }

    fun getInitResponseParts(): String? {
        val parts = initResponseParts

        if (parts == null) {
            return null
        }

        flushMedia(parts)
        val text = parts.toString().trim()

        return if (parts.length >= MAX_INIT_RESPONSE_PARTS_LENGTH) "$text ..." else text
    }

    fun appendPart(partId: Int, size: Int) {
        val parts = initResponseParts

        if (parts == null) {
            return
        }

        // A segment's media comes in many parts: told as one
        if (partId == UMPPartId.MEDIA) {
            initResponseMediaParts++
            initResponseMediaBytes += size
            return
        }

        flushMedia(parts)

        if (parts.length < MAX_INIT_RESPONSE_PARTS_LENGTH) {
            parts.append(' ').append(partId).append(':').append(size)
        }
    }

    fun appendSegment(mediaHeader: MediaHeader) {
        val parts = initResponseParts

        if (parts == null || parts.length >= MAX_INIT_RESPONSE_PARTS_LENGTH) {
            return
        }

        parts.append('(').append(mediaHeader.itag).append('/')

        val sequenceNumber = mediaHeader.sequence_number
        if (mediaHeader.is_init_seg == true) {
            parts.append("init")
        } else if (sequenceNumber != null) {
            parts.append(sequenceNumber)
        } else {
            parts.append('?')
        }

        parts.append(')')
    }

    private fun flushMedia(parts: StringBuilder) {
        if (initResponseMediaParts == 0) {
            return
        }

        if (parts.length < MAX_INIT_RESPONSE_PARTS_LENGTH) {
            parts.append(' ').append(UMPPartId.MEDIA).append('x').append(initResponseMediaParts).append(':').append(initResponseMediaBytes)
        }

        initResponseMediaParts = 0
        initResponseMediaBytes = 0
    }

    fun rememberPart(part: UMPPart) {
        val position = part.data.getPosition()

        // Where the response is read to, past the last part's within a response (its header and payload come between): not past it is
        // another response's first part
        if (position <= partTrailPosition) {
            partTrailCount = 0
        }

        partTrailPosition = position
        partTrailIds[partTrailCount % PART_TRAIL_LENGTH] = part.partId
        partTrailSizes[partTrailCount % PART_TRAIL_LENGTH] = part.size
        partTrailCount++
        appendPart(part.partId, part.size)
    }

    fun getPartTrail(): String {
        val trail = StringBuilder()

        for (i in Math.max(0, partTrailCount - PART_TRAIL_LENGTH) until partTrailCount) {
            if (trail.isNotEmpty()) {
                trail.append(' ')
            }

            trail.append(partTrailIds[i % PART_TRAIL_LENGTH]).append(':').append(partTrailSizes[i % PART_TRAIL_LENGTH])
        }

        return trail.toString()
    }

    private companion object {
        /**
         * How many of the parts read last a broken response tells (see #getPartTrail)
         */
        const val PART_TRAIL_LENGTH = 8

        /**
         * How long the parts of an init request's response are told (see #getInitResponseParts): past it, " ..."
         */
        const val MAX_INIT_RESPONSE_PARTS_LENGTH = 600
    }
}
