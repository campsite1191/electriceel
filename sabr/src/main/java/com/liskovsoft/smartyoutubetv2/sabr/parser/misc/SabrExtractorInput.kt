package com.liskovsoft.smartyoutubetv2.sabr.parser.misc

import androidx.media3.common.C
import androidx.media3.extractor.ExtractorInput
import com.liskovsoft.smartyoutubetv2.sabr.parser.SabrStream
import com.liskovsoft.smartyoutubetv2.sabr.parser.exceptions.PoTokenError
import com.liskovsoft.smartyoutubetv2.sabr.parser.exceptions.SabrBackoffError
import com.liskovsoft.smartyoutubetv2.sabr.parser.exceptions.SabrReloadPlayerError
import com.liskovsoft.smartyoutubetv2.sabr.parser.parts.MediaSegmentDataSabrPart
import com.liskovsoft.smartyoutubetv2.sabr.parser.parts.MediaSegmentEndSabrPart
import com.liskovsoft.smartyoutubetv2.sabr.parser.parts.PoTokenStatusSabrPart
import com.liskovsoft.smartyoutubetv2.sabr.parser.parts.PoTokenStatusSabrPart.PoTokenStatus
import com.liskovsoft.smartyoutubetv2.sabr.parser.parts.RefreshPlayerResponseSabrPart
import com.liskovsoft.sharedutils.mylogger.Log
import java.io.EOFException
import java.io.IOException

class SabrExtractorInput : ExtractorInput {
    private val sabrStream: SabrStream
    private var input: ExtractorInput? = null
    private var position: Long = 0
    private var startPosition: Long = 0
    private var remaining: Int = 0
    private var data: MediaSegmentDataSabrPart? = null

    /**
     * The init chunk's response was read up to the end of its init segment: the rest isn't
     */
    private var isInitEnded = false

    /**
     * Each live segment is read from the response's start position (see startsNextFile)
     */
    private val isLiveSegmentAFile: Boolean

    /**
     * Where the response's reading started: the position each live segment is read from
     */
    private var basePosition: Long = 0

    /**
     * Of the response's last segment read, -1 for none yet
     */
    private var lastSequenceNumber: Long = -1

    /**
     * A media segment (not an init segment) came in the response
     */
    private var hasMedia = false

    /**
     * The response was read to its end: told the stream once (see SabrStream#onResponseEnd), not at each read past it
     */
    private var isResponseEnded = false

    /**
     * An init request's response was told, once it was read as far as it is (see #tellInitResponse)
     */
    private var isInitResponseTold = false

    constructor(sabrStream: SabrStream) : this(sabrStream, false)

    /**
     * @param isLiveSegmentAFile a live segment of the format is a whole file (its own header), as a live WebM segment is
     */
    constructor(sabrStream: SabrStream, isLiveSegmentAFile: Boolean) {
        this.sabrStream = sabrStream
        this.isLiveSegmentAFile = isLiveSegmentAFile
    }

    /** Should be called before passing the extractor to a handler */
    fun init(input: ExtractorInput) {
        if (this.input === input) {
            return
        }

        if (this.input != null) {
            // A seek cancelled the chunk before: its load ended without the input disposed (see ContainerMediaChunk#load). Its segment
            // reads the response it came from, through the chunk source's one data source, which now reads this one: read on, it
            // swallowed this response's first bytes, and its next part was read out of step ("Unknown part encountered" 95-786 ms after
            // a seek, V9H5DRS0, AYTTSQJK, FVNAAYZD). This response is read from its own start.
            Log.w(TAG, "A new response before the last was disposed (a seek?): the last one's segment is dropped")
            data = null
            sabrStream.onNewResponse()
        }

        sabrStream.onResponseStart()
        this.input = input
        position = input.position
        startPosition = position
        basePosition = position
        lastSequenceNumber = -1
        remaining = C.LENGTH_UNSET
        isInitEnded = false
        hasMedia = false
        isResponseEnded = false
        isInitResponseTold = false
    }

    fun dispose() {
        val data = data

        if (data != null) {
            if (getAdvance() != data.contentLength.toLong()) {
                //throw new IllegalStateException("The SABR read isn't finished yet");
                Log.e(TAG, "User doing seek? The SABR read isn't finished yet")
            }
        }

        startPosition = 0
        input = null
        this.data = null
        isInitEnded = false
        position = C.POSITION_UNSET.toLong()
        lastSequenceNumber = -1
        remaining = C.LENGTH_UNSET
        hasMedia = false
        isResponseEnded = false
        isInitResponseTold = false
    }

    /**
     * Of a live stream's init request whose response wasn't cut at an init segment (see fetchData): the extractor read a sample, so the
     * formats came, which is all the init chunk is for, and the rest of the response isn't read. A live init response carried 256 KB to
     * 15 MB of media, read to its end and thrown away (an init chunk keeps no samples): 4A6ZHHRE iWrLeJy02tk's 256 KB were the same
     * bytes as its first media chunk, itg2FAfLG1s's were 660 KB (VOD inits 1-15 KB), and 6BX0H5B1 vmODopn6HyE's 4K ones 6.5-15.3 MB in
     * 0.4-1.6 s of the start. Only once the response's NextRequestPolicy came: the next request sends its cookie, and its wait is
     * honoured as at the init segment's cut. Why the cut missed them is in the debug line of its parts (see tellInitResponse).
     * Called by the extractor's adapter after a read that gave a sample.
     *
     * @return whether the response ends here: the extractor's read is its end
     */
    fun endInitResponseAtSample(): Boolean {
        if (isInitEnded || !sabrStream.isInitRequest() || !sabrStream.isLive() || !sabrStream.hasResponsePolicy()) {
            return false
        }

        tellInitResponse("read to its first sample, the rest skipped")
        isInitEnded = true
        data = null // the rest of its segment isn't read
        maybeThrowBackoffRequested() // its policy came already

        return true
    }

    @Throws(IOException::class)
    override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
        return forward(length) { newLength -> data!!.data.read(buffer, offset, newLength) }
    }

    @Throws(IOException::class)
    override fun readFully(buffer: ByteArray, offset: Int, length: Int) {
        readFully(buffer, offset, length, false)
    }

    @Throws(IOException::class)
    override fun readFully(
        buffer: ByteArray,
        offset: Int,
        length: Int,
        allowEndOfInput: Boolean
    ): Boolean {
        return forwardFully(length) { total, newLength ->
            data!!.data.readFully(buffer, offset + total, newLength, ALLOW_END_OF_INPUT)
        }
    }

    @Throws(IOException::class)
    override fun skip(length: Int): Int {
        return forward(length) { newLength -> data!!.data.skip(newLength) }
    }

    @Throws(IOException::class)
    override fun skipFully(length: Int) {
        skipFully(length, false)
    }

    @Throws(IOException::class)
    override fun skipFully(length: Int, allowEndOfInput: Boolean): Boolean {
        return forwardFully(length) { _, newLength ->
            data!!.data.skipFully(newLength, ALLOW_END_OF_INPUT)
        }
    }

    override fun getPosition(): Long {
        return getPositionInt()
    }

    override fun getLength(): Long {
        return remaining.toLong()
    }

    override fun <E : Throwable> setRetryPosition(p: Long, e: E) {
        throwShouldNotBeCalled()
    }

    override fun peek(target: ByteArray, offset: Int, length: Int): Int {
        throwShouldNotBeCalled()
        return -1
    }

    override fun peekFully(target: ByteArray, offset: Int, length: Int, allowEndOfInput: Boolean): Boolean {
        throwShouldNotBeCalled()
        return false
    }

    override fun peekFully(target: ByteArray, offset: Int, length: Int) {
        throwShouldNotBeCalled()
    }

    override fun advancePeekPosition(length: Int, allowEndOfInput: Boolean): Boolean {
        throwShouldNotBeCalled()
        return false
    }

    override fun advancePeekPosition(length: Int) {
        throwShouldNotBeCalled()
    }

    override fun resetPeekPosition() {
        throwShouldNotBeCalled()
    }

    override fun getPeekPosition(): Long {
        throwShouldNotBeCalled()
        return -1
    }

    private fun fetchData() {
        while (true) {
            val data = data

            if (data != null) {
                val advance = getAdvance()
                val length = data.contentLength.toLong()

                if (advance < length) {
                    break
                } else if (advance == length) {
                    this.data = null
                } else {
                    throwChunkBoundaryExceeded()
                }
            }

            if (isInitEnded) {
                break
            }

            val sabrPart = sabrStream.parse(input!!)

            // FIX: the init chunk's request is answered with the init segment, then a whole media segment (several MB in 4K).
            // Read to the end, it was thrown away and only then asked for again by the first media chunk: the video started
            // seconds later. Everything the next request needs (the cookie, the formats) comes before the init segment.
            // Not on a path whose new connections are slow (see setInitReadPolicy): HTTP/1.1 drops the connection of an answer cut, and
            // the first media chunk paid a new one, 2-7 s on two Shields' paths (23 starts of Z6EFKABX, PEXG2QKG and others). The rest
            // of the answer is one segment, read on the connection there already.
            if (sabrPart is MediaSegmentEndSabrPart && sabrPart.isInitSegment &&
                sabrStream.isInitRequest() && !isInitReadToEnd()
            ) {
                tellInitResponse("read to its init segment, the rest skipped")
                isInitEnded = true
                maybeThrowBackoffRequested() // its policy came before the init segment
                break
            }

            if (sabrPart == null) {
                if (sabrStream.isInitRequest()) {
                    tellInitResponse("read to its end") // not cut (see endInitResponseAtSample)
                }

                maybeThrowBackoffRequested()
                maybeThrowAttestationPending()
                break
            }

            if (sabrPart is MediaSegmentDataSabrPart) {
                this.data = sabrPart

                if (startsNextFile(sabrPart)) {
                    position = basePosition
                }

                lastSequenceNumber = sabrPart.sequenceNumber
                startPosition = position
                hasMedia = hasMedia || !sabrPart.isInitSegment
                break
            }

            // The server won't send any media until the player response is reloaded.
            // Ignoring this part leads to the endless init chunk loading loop.
            if (sabrPart is RefreshPlayerResponseSabrPart) {
                throwPlayerResponseReloadRequested(sabrPart)
            }

            // The server won't send media past its grace period (about a minute) with this poToken.
            // Ignoring this part stalls the playback there, at the same position after every reload.
            if (sabrPart is PoTokenStatusSabrPart) {
                throwIfAttestationRequired(sabrPart)
            }
        }
    }

    /**
     * A live segment after the response's first: read from the response's start position, as DASH reads each from its own file's.
     * A live WebM segment has its own EBML header and Segment: read on from the first's end, the extractor refused the second Segment
     * (Multiple Segment elements not supported), the chunk ended with its first segment and the rest of the response was thrown away,
     * then asked for again. On 2026-11-15, 5 of a 4K stream's responses after each start or seek: ~3 MB thrown away each.
     */
    private fun startsNextFile(part: MediaSegmentDataSabrPart): Boolean {
        return isLiveSegmentAFile && sabrStream.isLive() && !part.isInitSegment &&
                lastSequenceNumber != -1L && part.sequenceNumber != lastSequenceNumber
    }

    /**
     * A debug line of an init request's response, once read as far as it is: how it ended, its bytes read and its parts (see
     * SabrStream#getInitResponseParts). Live init responses carried media past where the cut should be (see endInitResponseAtSample),
     * and nothing told whether they had an init segment, or what came before it.
     */
    private fun tellInitResponse(howEnded: String) {
        if (isInitResponseTold) {
            return
        }

        isInitResponseTold = true
        Log.d(
            TAG, "Init response %s: %s bytes, parts: %s", howEnded,
            if (input != null) input!!.position - basePosition else -1,
            sabrStream.getInitResponseParts()
        )
    }

    private fun interface ForwardCallback {
        @Throws(IOException::class)
        fun forward(newLength: Int): Int
    }

    @Throws(IOException::class)
    private fun forward(length: Int, callback: ForwardCallback): Int {
        if (remaining == 0) {
            return C.RESULT_END_OF_INPUT
        }

        var length = length

        if (remaining != C.LENGTH_UNSET) {
            length = Math.min(length, remaining)
        }

        val result = forwardReal(length, callback)

        if (remaining != C.LENGTH_UNSET && result > 0) {
            remaining -= result
        }

        return result
    }

    @Throws(IOException::class)
    private fun forwardReal(length: Int, callback: ForwardCallback): Int {
        var result = C.RESULT_END_OF_INPUT

        fetchData()

        if (data == null) {
            return result
        }

        val newLength = Math.min(getRemaining(), length)
        result = callback.forward(newLength)

        if (result > 0) {
            position += result
        }

        return result
    }

    private fun interface ForwardFullyCallback {
        @Throws(IOException::class)
        fun forwardFully(total: Int, newLength: Int): Boolean
    }

    @Throws(IOException::class)
    private fun forwardFully(length: Int, callback: ForwardFullyCallback): Boolean {
        val exceeded = remaining != C.LENGTH_UNSET && length > remaining

        if (exceeded) {
            throwChunkBoundaryExceeded()
        }

        var length = length

        if (remaining != C.LENGTH_UNSET) {
            length = Math.min(length, remaining)
        }

        val result = forwardFullyReal(length, callback)

        if (remaining != C.LENGTH_UNSET) {
            remaining -= length
        }

        return result
    }

    @Throws(IOException::class)
    private fun forwardFullyReal(length: Int, callback: ForwardFullyCallback): Boolean {
        var result = false
        var total = 0

        while (true) {
            fetchData()

            if (data == null) {
                if (total > 0) {
                    throwEOFException()
                }

                break
            }

            val newLength = Math.min(getRemaining(), length - total)
            result = callback.forwardFully(total, newLength)

            if (!result) {
                throwEOFException()
            }

            position += newLength

            if (newLength == length - total) {
                break
            }

            total += newLength

            Log.e(TAG, "Continue forwardFully: total=%s, length=%s", total, length - total)
        }

        return result
    }

    private fun getPositionInt(): Long {
        return position
    }

    private fun getRemaining(): Int {
        return data!!.contentLength - getAdvance().toInt()
    }

    private fun getAdvance(): Long {
        return position - startPosition
    }

    /**
     * Whether an init request's answer is read to its end (see fetchData)
     */
    fun interface InitReadPolicy {
        fun isReadToEnd(): Boolean
    }

    companion object {
        private val TAG = SabrExtractorInput::class.java.simpleName
        private const val ALLOW_END_OF_INPUT = true
        private const val MIN_SWALLOW_BACKOFF_MS = 15_000 // 15 sec

        /**
         * Whether an init request's answer is read to its end, its connection kept for the next request, rather than cut at its init
         * segment (see fetchData): set by the app, null for never
         */
        @Volatile
        private var sInitReadPolicy: InitReadPolicy? = null

        /**
         * @param policy null: cut at the init segment always
         */
        @JvmStatic
        fun setInitReadPolicy(policy: InitReadPolicy?) {
            sInitReadPolicy = policy
        }

        private fun isInitReadToEnd(): Boolean {
            val policy = sInitReadPolicy

            return policy != null && policy.isReadToEnd()
        }

        @Throws(EOFException::class)
        private fun throwEOFException() {
            val msg = "EOF should never happened when reading SABR part"
            Log.e(TAG, msg)
            throw EOFException(msg)
        }

        private fun throwShouldNotBeCalled() {
            val msg = "The peek methods shouldn't be called in SABR extractor"
            Log.e(TAG, msg)
            throw UnsupportedOperationException(msg)
        }

        private fun throwChunkBoundaryExceeded() {
            val msg = "SABR chunk boundary exceeded"
            Log.e(TAG, msg)
            throw IllegalStateException(msg)
        }

        private fun throwPlayerResponseReloadRequested(sabrPart: RefreshPlayerResponseSabrPart) {
            throw SabrReloadPlayerError(sabrPart.reloadPlaybackToken)
        }

        /**
         * The stream ended. If the server told us to back off, honor it instead of re-requesting immediately - otherwise we burn exactly
         * the waiting period the server asked for.
         */
        private fun throwBackoffRequested(backoffMs: Int) {
            throw SabrBackoffError(backoffMs)
        }

        private fun throwIfAttestationRequired(sabrPart: PoTokenStatusSabrPart) {
            if (sabrPart.status == PoTokenStatus.INVALID || sabrPart.status == PoTokenStatus.MISSING) {
                throw PoTokenError(sabrPart.status)
            }
        }
    }

    /**
     * The response ended. Past its grace period with the poToken's attestation pending, the server answers each request with no
     * media, and the player stalled there for good (see SabrStream#onResponseEnd). The init chunk's response, cut at its init
     * segment, isn't one: it's ended before it ends.
     */
    private fun maybeThrowAttestationPending() {
        if (isResponseEnded || sabrStream.isInitRequest()) {
            return
        }

        isResponseEnded = true
        val status = sabrStream.onResponseEnd(hasMedia)

        if (status != null) {
            throw PoTokenError(status)
        }
    }

    private fun maybeThrowBackoffRequested() {
        val backoffMs = sabrStream.getBackoffTimeMs()

        if (backoffMs > MIN_SWALLOW_BACKOFF_MS) {
            throwBackoffRequested(backoffMs)
        }
    }
}
