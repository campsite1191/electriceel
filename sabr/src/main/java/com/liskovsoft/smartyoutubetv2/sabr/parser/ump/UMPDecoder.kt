package com.liskovsoft.smartyoutubetv2.sabr.parser.ump

import androidx.media3.extractor.ExtractorInput
import com.liskovsoft.sharedutils.helpers.Helpers
import java.io.ByteArrayInputStream
import java.io.IOException

open class UMPDecoder {
    fun decode(extractorInput: ExtractorInput): UMPPart? {
        try {
            val partType = readVarInt(extractorInput).toInt()
            if (partType == -1) {
                return null
            }

            val partSize = readVarInt(extractorInput).toInt()
            if (partSize == -1) {
                throw IllegalStateException("Unexpected EOF while reading part size")
            }

            return UMPPart(partType, partSize, extractorInput)
        } catch (e: IOException) {
            throw IllegalStateException(e)
        } catch (e: InterruptedException) {
            throw IllegalStateException(e)
        }
    }

    @Throws(IOException::class, InterruptedException::class)
    private fun readVarInt(input: StreamWrapper): Long {
        // https://web.archive.org/web/20250430054327/https://github.com/gsuberland/UMP_Format/blob/main/UMP_Format.md
        // https://web.archive.org/web/20250429151021/https://github.com/davidzeng0/innertube/blob/main/googlevideo/ump.md
        val buffer = ByteArray(1)
        var success = input.readFully(buffer, 0, 1, true)
        if (!success) {
            // Expected EOF
            return -1
        }

        var byteInt = (buffer[0].toInt() and 0xFF).toLong() // convert to unsigned (0..255)
        val size = varIntSize(byteInt)
        var result = 0L
        var shift = 0

        if (size != 5) {
            shift = 8 - size
            val mask = (1 shl shift) - 1
            result = result or (byteInt and mask.toLong())
        }

        for (i in Helpers.range(1, size - 1, 1)) {
            success = input.readFully(buffer, 0, 1, true)
            if (!success) {
                return -1
            }
            byteInt = (buffer[0].toInt() and 0xFF).toLong() // convert to unsigned (0..255)
            result = result or (byteInt shl shift)
            shift += 8
        }

        return result
    }

    //private long readVarInt(StreamWrapper input) throws IOException, InterruptedException {
    //    // https://web.archive.org/web/20250430054327/https://github.com/gsuberland/UMP_Format/blob/main/UMP_Format.md
    //    // https://web.archive.org/web/20250429151021/https://github.com/davidzeng0/innertube/blob/main/googlevideo/ump.md
    //    byte[] buffer = new byte[1];
    //    if (!input.readFully(buffer, 0, 1, true)) {
    //        return -1; // clean EOF before reading anything
    //    }
    //
    //    long first = buffer[0] & 0xFF;
    //    int size = varIntSize(first);
    //
    //    if (size < 1 || size > 5) {
    //        throw new IOException("Invalid VarInt size: " + size);
    //    }
    //
    //    int payloadBits = 8 - (size + 1);
    //    long result = first & ((1L << payloadBits) - 1);
    //    int shift = payloadBits;
    //
    //    for (int i = 1; i < size; i++) {
    //        if (!input.readFully(buffer, 0, 1, true)) {
    //            throw new EOFException("Unexpected EOF in VarInt");
    //        }
    //        long b = buffer[0] & 0xFF;
    //        result |= b << shift;
    //        shift += 8;
    //    }
    //
    //    return result;
    //}

    @Throws(IOException::class, InterruptedException::class)
    fun readVarInt(input: ExtractorInput): Long {
        return readVarInt(StreamWrapper { target, offset, length, allowEndOfInput ->
            input.readFully(target, offset, length, allowEndOfInput)
        })
    }

    @Throws(IOException::class, InterruptedException::class)
    fun readVarInt(inputStream: ByteArrayInputStream): Long {
        return readVarInt(StreamWrapper { target, offset, length, _ ->
            val numRead = inputStream.read(target, offset, length)
            numRead != -1
        })
    }

    private fun varIntSize(byteInt: Long): Int {
        return if (byteInt < 128) 1 else if (byteInt < 192) 2 else if (byteInt < 224) 3 else if (byteInt < 240) 4 else 5
    }

    private fun interface StreamWrapper {
        @Throws(IOException::class, InterruptedException::class)
        fun readFully(target: ByteArray, offset: Int, length: Int, allowEndOfInput: Boolean): Boolean
    }
}
