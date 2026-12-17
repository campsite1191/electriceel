package com.liskovsoft.appupdatechecker2.utils

import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream

/**
 * Replacement for prebuilt melautils.jar StreamUtils class.
 * This provides F-Droid compliant source code for the same functionality.
 */
open class StreamUtils {
    companion object {
        private const val BUFFER_SIZE = 8192

        /**
         * Reads an InputStream and returns its content as a String.
         */
        @JvmStatic
        @Throws(IOException::class)
        fun inputStreamToString(inputStream: InputStream?): String? {
            if (inputStream == null) {
                return null
            }

            val result = ByteArrayOutputStream()
            val buffer = ByteArray(BUFFER_SIZE)
            var length: Int

            while (true) {
                length = inputStream.read(buffer)
                if (length == -1) break
                result.write(buffer, 0, length)
            }

            return result.toString("UTF-8")
        }

        /**
         * Reads an InputStream to its end
         */
        @JvmStatic
        @Throws(IOException::class)
        fun inputStreamToBytes(inputStream: InputStream?): ByteArray {
            val result = ByteArrayOutputStream()
            val buffer = ByteArray(BUFFER_SIZE)
            var length: Int

            while (true) {
                length = inputStream!!.read(buffer)
                if (length == -1) break
                result.write(buffer, 0, length)
            }

            return result.toByteArray()
        }
    }
}
