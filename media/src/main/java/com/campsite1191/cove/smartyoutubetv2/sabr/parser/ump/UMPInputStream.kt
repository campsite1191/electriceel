package com.campsite1191.cove.smartyoutubetv2.sabr.parser.ump

import androidx.media3.common.C
import java.io.IOException
import java.io.InputStream

open class UMPInputStream(
    private val part: UMPPart
) : InputStream() {
    private var position = 0 // bytes read so far

    @Throws(IOException::class)
    override fun read(): Int {
        if (position >= part.size) return -1

        val buffer = ByteArray(1)
        val read = part.data.read(buffer, 0, 1)

        if (read == C.RESULT_END_OF_INPUT) return -1
        position += read
        return buffer[0].toInt() and 0xFF
    }

    @Throws(IOException::class)
    override fun read(b: ByteArray, off: Int, len: Int): Int {
        if (position >= part.size) return -1

        val toRead = Math.min(len, part.size - position)
        val read = part.data.read(b, off, toRead)

        if (read == C.RESULT_END_OF_INPUT) return -1
        position += read
        return read
    }

    @Throws(IOException::class)
    override fun skip(n: Long): Long {
        val toSkip = Math.min(n, (part.size - position).toLong()).toInt()
        val skipped = part.data.skip(toSkip)
        position += skipped
        return skipped.toLong()
    }

    override fun available(): Int {
        return part.size - position
    }
}
