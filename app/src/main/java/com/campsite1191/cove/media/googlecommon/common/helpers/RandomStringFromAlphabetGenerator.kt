package com.campsite1191.cove.media.googlecommon.common.helpers

import com.campsite1191.cove.sharedutils.helpers.Helpers
import java.security.SecureRandom
import java.util.Random

/**
 * Generates a random string from a predefined alphabet.
 */
object RandomStringFromAlphabetGenerator {
    private const val CONTENT_PLAYBACK_NONCE_ALPHABET =
        "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-_"

    /**
     * Generate a random string from an alphabet.
     *
     * @param alphabet the characters' alphabet to use
     * @param length   the length of the returned string (greater than 0)
     * @param random   [Random] (or better [SecureRandom]) used for generating the random string
     * @return a random string of the requested length made of only characters from the provided alphabet
     */
    @JvmStatic
    fun generate(alphabet: String, length: Int, random: Random): String {
        val stringBuilder = StringBuilder(length)
        for (i in 0 until length) {
            stringBuilder.append(alphabet[random.nextInt(alphabet.length)])
        }
        return stringBuilder.toString()
    }

    private fun generate(alphabet: String, length: Int): String {
        val bytes = randomByteGenerator(length)
        val stringBuilder = StringBuilder()
        for (b in bytes) {
            stringBuilder.append(alphabet[(b.toInt() and 63)])
        }
        return stringBuilder.toString()
    }

    private fun randomByteGenerator(length: Int): ByteArray {
        val bytes = ByteArray(length)
        SecureRandom().nextBytes(bytes)
        return bytes
    }

    /**
     * Generate a random string from an alphabet.
     *
     * @param length the length of the returned string (greater than 0)
     * @return a random string of the requested length made of only characters from the provided alphabet
     */
    @JvmStatic
    fun generate(length: Int): String = generate(CONTENT_PLAYBACK_NONCE_ALPHABET, length, Helpers.getRandom())

    /**
     * New YT implementation of CPN
     */
    @JvmStatic
    fun generate2(length: Int): String = generate(CONTENT_PLAYBACK_NONCE_ALPHABET, length)
}
